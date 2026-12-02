package co.joyeriapos.dominio.seguridad;

import co.joyeriapos.dominio.comun.Ids;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Quién cambió qué y cuándo. Solo se agregan registros; nunca se editan ni se borran.
 *
 * @param usuarioId nulo si el cambio lo hizo el sistema (por ejemplo, la instalación inicial)
 * @param sedeId    sede afectada; nula si el cambio es de toda la empresa (por ejemplo, una tarifa)
 * @param detalle   descripción legible del cambio
 */
public record RegistroAuditoria(UUID id, Instant fecha, UUID usuarioId, UUID sedeId, String accion, String entidad,
                                UUID entidadId, String detalle) {

    public RegistroAuditoria {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(fecha, "fecha");
        Objects.requireNonNull(accion, "accion");
        Objects.requireNonNull(entidad, "entidad");
        detalle = detalle == null ? "" : detalle;
    }

    public static RegistroAuditoria de(Alcance quien, UUID sedeId, String accion, String entidad, UUID entidadId,
                                       String detalle, Instant ahora) {
        return new RegistroAuditoria(Ids.nuevo(), ahora, quien == null ? null : quien.usuarioId(), sedeId, accion,
                entidad, entidadId, detalle);
    }
}
