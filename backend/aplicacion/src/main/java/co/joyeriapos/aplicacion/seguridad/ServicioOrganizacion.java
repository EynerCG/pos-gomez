package co.joyeriapos.aplicacion.seguridad;

import co.joyeriapos.aplicacion.NoEncontradoException;
import co.joyeriapos.dominio.comun.ReglaNegocioException;
import co.joyeriapos.dominio.seguridad.Alcance;
import co.joyeriapos.dominio.seguridad.Dispositivo;
import co.joyeriapos.dominio.seguridad.FueraDeAlcanceException;
import co.joyeriapos.dominio.seguridad.Permiso;
import co.joyeriapos.dominio.seguridad.Rol;
import co.joyeriapos.dominio.seguridad.Sede;
import co.joyeriapos.dominio.seguridad.Usuario;

import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Sedes, usuarios y cajas. Solo el dueño los crea o cambia; el administrador solo ve lo de su sede.
 * Cada cambio queda en la auditoría.
 */
public class ServicioOrganizacion {

    static final int LARGO_MINIMO_CONTRASENA = 8;

    private final Puertos.SedeRepositorio sedes;
    private final Puertos.UsuarioRepositorio usuarios;
    private final Puertos.DispositivoRepositorio dispositivos;
    private final Puertos.SesionRepositorio sesiones;
    private final Puertos.CifradorContrasenas cifrador;
    private final Auditor auditor;
    private final Clock reloj;

    public ServicioOrganizacion(Puertos.SedeRepositorio sedes, Puertos.UsuarioRepositorio usuarios,
                                Puertos.DispositivoRepositorio dispositivos, Puertos.SesionRepositorio sesiones,
                                Puertos.CifradorContrasenas cifrador, Auditor auditor, Clock reloj) {
        this.sedes = sedes;
        this.usuarios = usuarios;
        this.dispositivos = dispositivos;
        this.sesiones = sesiones;
        this.cifrador = cifrador;
        this.auditor = auditor;
        this.reloj = reloj;
    }

    // ---------- Instalación ----------

    /** Crea el primer dueño. Solo funciona mientras no exista ningún usuario. */
    public Usuario instalarDueno(String usuario, String nombre, String contrasena) {
        if (usuarios.hayAlguno()) {
            throw new ReglaNegocioException("El sistema ya tiene usuarios: la instalación inicial no se repite");
        }
        validarContrasena(contrasena);
        Usuario dueno = Usuario.nuevo(usuario, nombre, cifrador.cifrar(contrasena), Rol.DUENO, null, reloj.instant());
        usuarios.guardar(dueno);
        auditor.registrar(null, null, "INSTALAR_DUENO", "usuario", dueno.id(), "Usuario " + dueno.usuario());
        return dueno;
    }

    // ---------- Sedes ----------

    public Sede crearSede(Alcance quien, String nombre, String direccion) {
        quien.exigir(Permiso.ADMINISTRAR_SISTEMA);
        Sede sede = Sede.nueva(nombre, direccion);
        sedes.guardar(sede);
        auditor.registrar(quien, sede.id(), "CREAR_SEDE", "sede", sede.id(), sede.nombre());
        return sede;
    }

    public List<Sede> listarSedes(Alcance quien) {
        return sedes.todas().stream().filter(s -> quien.incluye(s.id()))
                .sorted(Comparator.comparing(Sede::nombre)).toList();
    }

    public Sede sede(Alcance quien, UUID id) {
        Sede sede = sedes.porId(id).orElseThrow(() -> new NoEncontradoException("No encontrado"));
        quien.exigirSede(sede.id());
        return sede;
    }

    // ---------- Usuarios ----------

    public Usuario crearUsuario(Alcance quien, String usuario, String nombre, String contrasena, Rol rol, UUID sedeId) {
        quien.exigir(Permiso.ADMINISTRAR_SISTEMA);
        validarContrasena(contrasena);
        if (sedeId != null) {
            sedes.porId(sedeId).filter(Sede::activa)
                    .orElseThrow(() -> new ReglaNegocioException("La sede no existe o está inactiva"));
        }
        if (usuarios.porUsuario(Usuario.normalizar(usuario)).isPresent()) {
            throw new ReglaNegocioException("Ya existe un usuario con ese nombre de ingreso");
        }
        Usuario nuevo = Usuario.nuevo(usuario, nombre, cifrador.cifrar(contrasena), rol, sedeId, reloj.instant());
        usuarios.guardar(nuevo);
        auditor.registrar(quien, sedeId, "CREAR_USUARIO", "usuario", nuevo.id(), nuevo.usuario() + " como " + rol);
        return nuevo;
    }

    /** El dueño ve todos; el administrador solo los de su sede. */
    public List<Usuario> listarUsuarios(Alcance quien) {
        return usuarios.todos().stream()
                .filter(u -> quien.todasLasSedes() || (u.sedeId() != null && quien.incluye(u.sedeId())))
                .sorted(Comparator.comparing(Usuario::usuario)).toList();
    }

    public Usuario cambiarActivo(Alcance quien, UUID usuarioId, boolean activo) {
        quien.exigir(Permiso.ADMINISTRAR_SISTEMA);
        Usuario u = usuarios.porId(usuarioId).orElseThrow(() -> new NoEncontradoException("No encontrado"));
        if (u.id().equals(quien.usuarioId()) && !activo) {
            throw new ReglaNegocioException("No puedes desactivar tu propio usuario");
        }
        Usuario cambiado = u.conActivo(activo, reloj.instant());
        usuarios.guardar(cambiado);
        if (!activo) {
            sesiones.revocarTodas(u.id());
        }
        auditor.registrar(quien, u.sedeId(), activo ? "ACTIVAR_USUARIO" : "DESACTIVAR_USUARIO", "usuario", u.id(),
                u.usuario());
        return cambiado;
    }

    /** Cada usuario cambia su propia contraseña; cierra sus otras sesiones. */
    public void cambiarContrasena(Alcance quien, String actual, String nueva) {
        Usuario u = usuarios.porId(quien.usuarioId()).orElseThrow(() -> new NoEncontradoException("No encontrado"));
        if (actual == null || !cifrador.coincide(actual, u.hashContrasena())) {
            throw new AutenticacionFallidaException("La contraseña actual no es correcta");
        }
        validarContrasena(nueva);
        usuarios.guardar(u.conContrasena(cifrador.cifrar(nueva), reloj.instant()));
        sesiones.revocarTodas(u.id());
        auditor.registrar(quien, u.sedeId(), "CAMBIAR_CONTRASENA", "usuario", u.id(), u.usuario());
    }

    // ---------- Dispositivos (cajas) ----------

    /** Resultado del registro: el secreto en claro se muestra una sola vez para configurar la caja. */
    public record CajaRegistrada(Dispositivo dispositivo, String secreto) {
    }

    public CajaRegistrada registrarCaja(Alcance quien, String nombre, UUID sedeId, String prefijo) {
        quien.exigir(Permiso.ADMINISTRAR_SISTEMA);
        sedes.porId(sedeId).filter(Sede::activa)
                .orElseThrow(() -> new ReglaNegocioException("La sede no existe o está inactiva"));
        String prefijoNormal = prefijo == null ? "" : prefijo.strip().toUpperCase(Locale.ROOT);
        if (dispositivos.existePrefijo(prefijoNormal)) {
            throw new ReglaNegocioException("Ya hay una caja con el prefijo " + prefijoNormal);
        }
        String secreto = Secretos.nuevo();
        Dispositivo caja = Dispositivo.nuevo(nombre, sedeId, prefijoNormal, Secretos.hash(secreto), reloj.instant());
        dispositivos.guardar(caja);
        auditor.registrar(quien, sedeId, "REGISTRAR_CAJA", "dispositivo", caja.id(), caja.nombre() + " " + caja.prefijo());
        return new CajaRegistrada(caja, secreto);
    }

    public List<Dispositivo> listarCajas(Alcance quien) {
        return dispositivos.todos().stream().filter(d -> quien.incluye(d.sedeId()))
                .sorted(Comparator.comparing(Dispositivo::prefijo)).toList();
    }

    public Dispositivo revocarCaja(Alcance quien, UUID id) {
        quien.exigir(Permiso.ADMINISTRAR_SISTEMA);
        Dispositivo caja = dispositivos.porId(id).orElseThrow(() -> new NoEncontradoException("No encontrado"));
        Dispositivo revocada = caja.revocar();
        dispositivos.guardar(revocada);
        auditor.registrar(quien, caja.sedeId(), "REVOCAR_CAJA", "dispositivo", caja.id(), caja.nombre());
        return revocada;
    }

    /**
     * Identifica a la caja que sincroniza. Una caja revocada o con secreto incorrecto queda fuera.
     * Registra la hora de la última sincronización.
     */
    public Dispositivo autenticarCaja(UUID id, String secreto) {
        Dispositivo caja = id == null ? null : dispositivos.porId(id).orElse(null);
        if (caja == null || caja.revocado() || secreto == null
                || !Secretos.iguales(caja.hashSecreto(), Secretos.hash(secreto))) {
            throw new AutenticacionFallidaException("Caja no autorizada");
        }
        Dispositivo actualizada = caja.conSincronizacion(reloj.instant());
        dispositivos.guardar(actualizada);
        return actualizada;
    }

    /** Usuarios que una caja necesita para dejar entrar sin conexión: los de su sede y los dueños. */
    public List<Usuario> usuariosParaCaja(Dispositivo caja) {
        return usuarios.todos().stream()
                .filter(u -> u.rol() == Rol.DUENO || caja.sedeId().equals(u.sedeId()))
                .toList();
    }

    public Sede sedeDeCaja(Dispositivo caja) {
        return sedes.porId(caja.sedeId()).orElseThrow(FueraDeAlcanceException::new);
    }

    private static void validarContrasena(String contrasena) {
        if (contrasena == null || contrasena.length() < LARGO_MINIMO_CONTRASENA) {
            throw new ReglaNegocioException("La contraseña debe tener al menos " + LARGO_MINIMO_CONTRASENA + " caracteres");
        }
    }
}
