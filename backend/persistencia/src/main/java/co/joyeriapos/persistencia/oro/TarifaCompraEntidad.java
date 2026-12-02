package co.joyeriapos.persistencia.oro;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "tarifas_compra")
public class TarifaCompraEntidad {

    @Id
    @Column(length = 36)
    String id;

    @Column(name = "ley_id", length = 36, nullable = false)
    String leyId;

    @Column(name = "exacto_centavos", nullable = false)
    long exactoCentavos;

    @Column(name = "precio_centavos", nullable = false)
    long precioCentavos;

    @Column(name = "vigente_desde_ms", nullable = false)
    long vigenteDesdeMs;

    @Column(name = "fuente", length = 120, nullable = false)
    String fuente;

    @Column(name = "responsable_id", length = 36)
    String responsableId;

    @Column(name = "cotizacion_id", length = 36)
    String cotizacionId;

    @Column(name = "margen_centesimas")
    Integer margenCentesimas;


    protected TarifaCompraEntidad() {
    }
}
