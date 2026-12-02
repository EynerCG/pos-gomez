package co.joyeriapos.persistencia;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "ventas")
public class VentaEntidad {

    @Id
    @Column(length = 36)
    String id;

    @Column(name = "clave_idempotencia", length = 36, nullable = false, unique = true)
    String claveIdempotencia;

    @Column(name = "pieza_id", length = 36, nullable = false)
    String piezaId;

    @Column(name = "precio_centavos", nullable = false)
    long precioCentavos;

    @Column(name = "fecha_ms", nullable = false)
    long fechaMs;

    @Column(length = 20, nullable = false)
    String estado;

    protected VentaEntidad() {
    }
}
