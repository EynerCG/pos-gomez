package co.joyeriapos.local.sync;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Fila de la cola de salida: una venta local que todavía no confirma la nube. */
@Entity
@Table(name = "cola_salida")
public class SalidaEntidad {

    @Id
    @Column(length = 36)
    String id;

    @Column(name = "venta_id", length = 36, nullable = false, unique = true)
    String ventaId;

    @Column(name = "pieza_id", length = 36, nullable = false)
    String piezaId;

    @Column(name = "creado_ms", nullable = false)
    long creadoMs;

    @Column(name = "enviado_ms")
    Long enviadoMs;

    @Column(nullable = false)
    int intentos;

    @Column(name = "ultimo_error", length = 500)
    String ultimoError;

    protected SalidaEntidad() {
    }

    SalidaEntidad(String id, String ventaId, String piezaId, long creadoMs) {
        this.id = id;
        this.ventaId = ventaId;
        this.piezaId = piezaId;
        this.creadoMs = creadoMs;
    }
}
