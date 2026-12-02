package co.joyeriapos.aplicacion.seguridad;

import co.joyeriapos.dominio.seguridad.Dispositivo;
import co.joyeriapos.dominio.seguridad.RegistroAuditoria;
import co.joyeriapos.dominio.seguridad.Sede;
import co.joyeriapos.dominio.seguridad.Usuario;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Puertos de salida del módulo de seguridad. Los implementan los adaptadores (JPA, Argon2, JWT). */
public final class Puertos {

    private Puertos() {
    }

    public interface SedeRepositorio {
        void guardar(Sede sede);

        Optional<Sede> porId(UUID id);

        List<Sede> todas();
    }

    public interface UsuarioRepositorio {
        void guardar(Usuario usuario);

        Optional<Usuario> porId(UUID id);

        Optional<Usuario> porUsuario(String usuario);

        List<Usuario> todos();

        boolean hayAlguno();
    }

    public interface DispositivoRepositorio {
        void guardar(Dispositivo dispositivo);

        Optional<Dispositivo> porId(UUID id);

        List<Dispositivo> todos();

        boolean existePrefijo(String prefijo);
    }

    /**
     * Sesión abierta con un token de renovación. Solo se guarda el hash del token.
     *
     * @param reemplazadaPor sesión que la sustituyó al renovar; si un token ya renovado se vuelve a usar,
     *                       alguien lo copió y se cierran todas las sesiones del usuario
     */
    public record Sesion(UUID id, UUID usuarioId, String hashToken, Instant creada, Instant expira, boolean revocada,
                  UUID reemplazadaPor) {
    }

    public interface SesionRepositorio {
        void guardar(Sesion sesion);

        Optional<Sesion> porHash(String hashToken);

        void revocarTodas(UUID usuarioId);
    }

    public interface AuditoriaRepositorio {
        void registrar(RegistroAuditoria registro);

        /** Los más recientes primero. */
        List<RegistroAuditoria> recientes(int limite);
    }

    /** Hash de contraseñas (Argon2 en el adaptador). */
    public interface CifradorContrasenas {
        String cifrar(String contrasena);

        boolean coincide(String contrasena, String hash);
    }

    /** Emite el token de acceso corto (JWT en el adaptador). */
    public interface EmisorTokens {
        TokenAcceso emitir(Usuario usuario);
    }

    public record TokenAcceso(String valor, Instant expira) {
    }
}
