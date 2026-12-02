package co.joyeriapos.persistencia;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "tarifas")
public class TarifaEntidad {

    @Id
    @Column(length = 36)
    String id;

    @Column(length = 20, nullable = false)
    String metal;

    @Column(name = "venta_centavos", nullable = false)
    long ventaCentavos;

    @Column(name = "compra_centavos", nullable = false)
    long compraCentavos;

    @Column(name = "vigente_desde_ms", nullable = false)
    long vigenteDesdeMs;

    protected TarifaEntidad() {
    }
}
