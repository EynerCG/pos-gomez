package co.joyeriapos.dominio.seguridad;

import co.joyeriapos.dominio.comun.Ids;
import co.joyeriapos.dominio.comun.ReglaNegocioException;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Persona que entra al sistema.
 *
 * @param usuario          nombre de ingreso, en minúsculas y único
 * @param hashContrasena   hash Argon2 (nunca la contraseña)
 * @param sedeId           obligatoria para el administrador; nula para el dueño
 * @param intentosFallidos ingresos fallidos seguidos desde el último éxito
 * @param bloqueadoHasta   nulo si no está bloqueado
 */
public record Usuario(UUID id, String usuario, String nombre, String hashContrasena, Rol rol, UUID sedeId,
                      boolean activo, int intentosFallidos, Instant bloqueadoHasta, Instant actualizado) {

    public static final int MAXIMO_INTENTOS = 5;
    public static final Duration BLOQUEO = Duration.ofMinutes(15);

    public Usuario {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(rol, "rol");
        Objects.requireNonNull(hashContrasena, "hashContrasena");
        Objects.requireNonNull(actualizado, "actualizado");
        usuario = normalizar(usuario);
        if (!usuario.matches("[a-z0-9._-]{3,40}")) {
            throw new ReglaNegocioException("El usuario debe tener de 3 a 40 letras, números, punto, guion o guion bajo");
        }
        if (nombre == null || nombre.isBlank()) {
            throw new ReglaNegocioException("El usuario necesita un nombre");
        }
        nombre = nombre.strip();
        if (rol == Rol.ADMINISTRADOR && sedeId == null) {
            throw new ReglaNegocioException("Un administrador debe tener una sede");
        }
        if (rol == Rol.DUENO && sedeId != null) {
            throw new ReglaNegocioException("El dueño ve todas las sedes: no se le asigna una");
        }
        if (intentosFallidos < 0) {
            throw new IllegalArgumentException("intentosFallidos");
        }
    }

    public static String normalizar(String usuario) {
        return usuario == null ? "" : usuario.strip().toLowerCase(Locale.ROOT);
    }

    public static Usuario nuevo(String usuario, String nombre, String hashContrasena, Rol rol, UUID sedeId,
                                Instant ahora) {
        return new Usuario(Ids.nuevo(), usuario, nombre, hashContrasena, rol, sedeId, true, 0, null, ahora);
    }

    public boolean bloqueado(Instant ahora) {
        return bloqueadoHasta != null && ahora.isBefore(bloqueadoHasta);
    }

    /** Suma un intento fallido; al llegar al máximo bloquea por {@link #BLOQUEO} y reinicia la cuenta. */
    public Usuario conIntentoFallido(Instant ahora) {
        int intentos = intentosFallidos + 1;
        boolean bloquear = intentos >= MAXIMO_INTENTOS;
        return new Usuario(id, usuario, nombre, hashContrasena, rol, sedeId, activo, bloquear ? 0 : intentos,
                bloquear ? ahora.plus(BLOQUEO) : bloqueadoHasta, ahora);
    }

    public Usuario conIngresoExitoso(Instant ahora) {
        return new Usuario(id, usuario, nombre, hashContrasena, rol, sedeId, activo, 0, null, ahora);
    }

    public Usuario conActivo(boolean nuevoActivo, Instant ahora) {
        return new Usuario(id, usuario, nombre, hashContrasena, rol, sedeId, nuevoActivo, 0, null, ahora);
    }

    public Usuario conContrasena(String nuevoHash, Instant ahora) {
        return new Usuario(id, usuario, nombre, nuevoHash, rol, sedeId, activo, 0, null, ahora);
    }
}
