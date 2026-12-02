package co.joyeriapos.aplicacion.seguridad;

import co.joyeriapos.dominio.comun.Ids;
import co.joyeriapos.dominio.seguridad.Usuario;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Ingreso, renovación y cierre de sesión.
 * <ul>
 *   <li>Token de acceso corto (JWT, minutos) para cada petición.</li>
 *   <li>Token de renovación largo (días), de un solo uso: al renovar se entrega uno nuevo.
 *       Si alguien reutiliza uno ya renovado, se cierran todas las sesiones del usuario.</li>
 *   <li>Cinco intentos fallidos bloquean la cuenta 15 minutos.</li>
 * </ul>
 */
public class ServicioSesiones {

    static final Duration DURACION_RENOVACION = Duration.ofDays(30);
    static final String MENSAJE_FALLO = "Usuario o contraseña incorrectos, o cuenta bloqueada por unos minutos";

    private final Puertos.UsuarioRepositorio usuarios;
    private final Puertos.SesionRepositorio sesiones;
    private final Puertos.CifradorContrasenas cifrador;
    private final Puertos.EmisorTokens emisor;
    private final Clock reloj;
    /** Hash de relleno: si el usuario no existe se verifica igual, para que no se note en el tiempo de respuesta. */
    private final String hashRelleno;

    public ServicioSesiones(Puertos.UsuarioRepositorio usuarios, Puertos.SesionRepositorio sesiones,
                            Puertos.CifradorContrasenas cifrador, Puertos.EmisorTokens emisor, Clock reloj) {
        this.usuarios = usuarios;
        this.sesiones = sesiones;
        this.cifrador = cifrador;
        this.emisor = emisor;
        this.reloj = reloj;
        this.hashRelleno = cifrador.cifrar(Secretos.nuevo());
    }

    public record Ingreso(Usuario usuario, Puertos.TokenAcceso acceso, String tokenRenovacion, Instant renovacionExpira) {
    }

    public Ingreso ingresar(String usuario, String contrasena) {
        Instant ahora = reloj.instant();
        Optional<Usuario> encontrado = usuarios.porUsuario(Usuario.normalizar(usuario));
        if (encontrado.isEmpty()) {
            cifrador.coincide(contrasena == null ? "" : contrasena, hashRelleno);
            throw new AutenticacionFallidaException(MENSAJE_FALLO);
        }
        Usuario u = encontrado.get();
        if (!u.activo() || u.bloqueado(ahora)) {
            throw new AutenticacionFallidaException(MENSAJE_FALLO);
        }
        if (contrasena == null || !cifrador.coincide(contrasena, u.hashContrasena())) {
            usuarios.guardar(u.conIntentoFallido(ahora));
            throw new AutenticacionFallidaException(MENSAJE_FALLO);
        }
        Usuario actualizado = u.intentosFallidos() == 0 && u.bloqueadoHasta() == null ? u : u.conIngresoExitoso(ahora);
        if (actualizado != u) {
            usuarios.guardar(actualizado);
        }
        return abrirSesion(actualizado, ahora);
    }

    public Ingreso renovar(String tokenRenovacion) {
        Instant ahora = reloj.instant();
        Puertos.Sesion sesion = sesiones.porHash(Secretos.hash(tokenRenovacion == null ? "" : tokenRenovacion))
                .orElseThrow(() -> new AutenticacionFallidaException("Sesión no válida"));
        if (sesion.reemplazadaPor() != null) {
            // Un token ya usado volvió a llegar: alguien lo copió. Se cierra todo.
            sesiones.revocarTodas(sesion.usuarioId());
            throw new AutenticacionFallidaException("Sesión no válida");
        }
        if (sesion.revocada() || !ahora.isBefore(sesion.expira())) {
            throw new AutenticacionFallidaException("Sesión vencida");
        }
        Usuario usuario = usuarios.porId(sesion.usuarioId())
                .filter(Usuario::activo)
                .orElseThrow(() -> new AutenticacionFallidaException("Sesión no válida"));
        Ingreso nuevo = abrirSesion(usuario, ahora);
        Puertos.Sesion nuevaSesion = sesiones.porHash(Secretos.hash(nuevo.tokenRenovacion())).orElseThrow();
        sesiones.guardar(new Puertos.Sesion(sesion.id(), sesion.usuarioId(), sesion.hashToken(), sesion.creada(),
                sesion.expira(), true, nuevaSesion.id()));
        return nuevo;
    }

    public void salir(String tokenRenovacion) {
        sesiones.porHash(Secretos.hash(tokenRenovacion == null ? "" : tokenRenovacion))
                .ifPresent(s -> sesiones.guardar(new Puertos.Sesion(s.id(), s.usuarioId(), s.hashToken(), s.creada(),
                        s.expira(), true, s.reemplazadaPor())));
    }

    private Ingreso abrirSesion(Usuario usuario, Instant ahora) {
        String token = Secretos.nuevo();
        Instant expira = ahora.plus(DURACION_RENOVACION);
        sesiones.guardar(new Puertos.Sesion(Ids.nuevo(), usuario.id(), Secretos.hash(token), ahora, expira, false, null));
        return new Ingreso(usuario, emisor.emitir(usuario), token, expira);
    }
}
