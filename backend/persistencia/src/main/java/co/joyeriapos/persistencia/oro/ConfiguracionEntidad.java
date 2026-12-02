package co.joyeriapos.persistencia.oro;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "configuracion")
public class ConfiguracionEntidad {

    @Id
    @Column(length = 10)
    String id;

    @Column(name = "redondeo_tarifa_modo", nullable = false)
    String redondeoTarifaModo;

    @Column(name = "redondeo_tarifa_centavos", nullable = false)
    long redondeoTarifaCentavos;

    @Column(name = "redondeo_total_modo", nullable = false)
    String redondeoTotalModo;

    @Column(name = "redondeo_total_centavos", nullable = false)
    long redondeoTotalCentavos;

    @Column(name = "margen_compra_centesimas", nullable = false)
    int margenCompraCentesimas;

    @Column(name = "antiguedad_maxima_min", nullable = false)
    int antiguedadMaximaMin;

    @Column(name = "ajuste_maximo_centesimas", nullable = false)
    int ajusteMaximoCentesimas;

    @Column(name = "merma_tolerada_centesimas", nullable = false)
    int mermaToleradaCentesimas;

    @Column(name = "empresa_nombre", nullable = false)
    String empresaNombre;

    @Column(name = "empresa_nit", nullable = false)
    String empresaNit;

    @Column(name = "empresa_direccion", nullable = false)
    String empresaDireccion;

    @Column(name = "empresa_telefono", nullable = false)
    String empresaTelefono;

    @Column(name = "actualizado_ms", nullable = false)
    long actualizadoMs;


    protected ConfiguracionEntidad() {
    }
}
