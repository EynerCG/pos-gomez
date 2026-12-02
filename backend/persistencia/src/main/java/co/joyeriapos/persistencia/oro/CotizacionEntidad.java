package co.joyeriapos.persistencia.oro;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "cotizaciones_referencia")
public class CotizacionEntidad {

    @Id
    @Column(length = 36)
    String id;

    @Column(name = "gramo_fino_centavos", nullable = false)
    long gramoFinoCentavos;

    @Column(name = "usd_onza_mil")
    Long usdOnzaMil;

    @Column(name = "trm_mil")
    Long trmMil;

    @Column(name = "fuente", length = 120, nullable = false)
    String fuente;

    @Column(name = "fecha_ms", nullable = false)
    long fechaMs;

    @Column(name = "responsable_id", length = 36)
    String responsableId;


    protected CotizacionEntidad() {
    }
}
