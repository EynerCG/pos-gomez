package co.joyeriapos.dominio.oro;

import co.joyeriapos.dominio.comun.Dinero;
import co.joyeriapos.dominio.comun.ReglaNegocioException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Cómo se redondea un valor para cobrar o pagar (decisión del 2026-12-01): el valor exacto siempre
 * se calcula y se guarda; el redondeo es opcional, hacia abajo o hacia arriba, a un múltiplo.
 *
 * @param multiplo por ejemplo $50, $100 o $1.000; se ignora con el modo {@link Modo#NINGUNO}
 */
public record Redondeo(Modo modo, Dinero multiplo) {

    public enum Modo {
        /** Se usa el valor exacto (al centavo). */
        NINGUNO,
        ABAJO,
        ARRIBA
    }

    public static final Redondeo NINGUNO = new Redondeo(Modo.NINGUNO, Dinero.desdeCentavos(100));

    public Redondeo {
        Objects.requireNonNull(modo, "modo");
        Objects.requireNonNull(multiplo, "multiplo");
        if (modo != Modo.NINGUNO && multiplo.valor().signum() == 0) {
            throw new ReglaNegocioException("El múltiplo de redondeo debe ser mayor a 0");
        }
    }

    public Dinero aplicar(Dinero exacto) {
        if (modo == Modo.NINGUNO) {
            return exacto;
        }
        RoundingMode sentido = modo == Modo.ABAJO ? RoundingMode.FLOOR : RoundingMode.CEILING;
        BigDecimal veces = exacto.valor().divide(multiplo.valor(), 0, sentido);
        return new Dinero(veces.multiply(multiplo.valor()));
    }

    public Precio precio(Dinero exacto) {
        return new Precio(exacto, aplicar(exacto));
    }
}
