package co.joyeriapos.dominio.seguridad;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Quién está operando y sobre qué sedes. Todo caso de uso que lee o escribe datos de una
 * sede la verifica aquí: el filtro vive en el backend, no en la interfaz.
 *
 * @param sedeId sede del administrador; vacía para el dueño, que ve todas
 */
public record Alcance(UUID usuarioId, Rol rol, Optional<UUID> sedeId) {

    public Alcance {
        Objects.requireNonNull(usuarioId, "usuarioId");
        Objects.requireNonNull(rol, "rol");
        Objects.requireNonNull(sedeId, "sedeId");
        if (rol == Rol.ADMINISTRADOR && sedeId.isEmpty()) {
            throw new IllegalArgumentException("Un administrador siempre tiene sede");
        }
    }

    public static Alcance de(Usuario usuario) {
        return new Alcance(usuario.id(), usuario.rol(), Optional.ofNullable(usuario.sedeId()));
    }

    public boolean todasLasSedes() {
        return rol == Rol.DUENO;
    }

    public boolean incluye(UUID sede) {
        return todasLasSedes() || sedeId.get().equals(sede);
    }

    /** Lanza {@link AccesoDenegadoException} si el rol no tiene el permiso. */
    public void exigir(Permiso permiso) {
        if (!MatrizPermisos.permite(rol, permiso)) {
            throw new AccesoDenegadoException("Tu rol no permite: " + permiso);
        }
    }

    /** Lanza {@link FueraDeAlcanceException} si la sede no es visible para este usuario. */
    public void exigirSede(UUID sede) {
        if (!incluye(sede)) {
            throw new FueraDeAlcanceException();
        }
    }

    /** Exige ambos: el permiso y que la sede esté en su alcance. */
    public void exigir(Permiso permiso, UUID sede) {
        exigir(permiso);
        exigirSede(sede);
    }
}
