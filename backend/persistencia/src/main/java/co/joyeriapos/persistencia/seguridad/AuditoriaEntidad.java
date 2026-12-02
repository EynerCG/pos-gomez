package co.joyeriapos.persistencia.seguridad;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "auditoria")
public class AuditoriaEntidad {

    @Id
    @Column(length = 36)
    String id;

    @Column(name = "fecha_ms", nullable = false)
    long fechaMs;

    @Column(name = "usuario_id", length = 36)
    String usuarioId;

    @Column(name = "sede_id", length = 36)
    String sedeId;

    @Column(length = 40, nullable = false)
    String accion;

    @Column(length = 40, nullable = false)
    String entidad;

    @Column(name = "entidad_id", length = 36)
    String entidadId;

    @Column(length = 1000, nullable = false)
    String detalle;

    protected AuditoriaEntidad() {
    }
}
