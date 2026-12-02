package co.joyeriapos.dominio.oro;

import co.joyeriapos.dominio.comun.Dinero;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Un valor con su exacto y su redondeado. La diferencia queda registrada para el cuadre de caja.
 *
 * @param exacto     calculado al centavo
 * @param redondeado el que se cobra o paga (igual al exacto si no hay redondeo)
 */
public record Precio(Dinero exacto, Dinero redondeado) {

    public Precio {
        Objects.requireNonNull(exacto, "exacto");
        Objects.requireNonNull(redondeado, "redondeado");
    }

    /** Positiva si se redondeó hacia arriba, negativa si hacia abajo. */
    public BigDecimal diferencia() {
        return redondeado.valor().subtract(exacto.valor());
    }
}
