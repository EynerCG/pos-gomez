package co.posgomez.domain.gold;

import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.common.Money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * How an amount is rounded to collect or pay (decision of 2026-12-01): the exact amount is always
 * calculated and stored; rounding is optional, down or up, to a multiple.
 *
 * @param multiple for example $50, $100 or $1,000; ignored with {@link Mode#NONE}
 */
public record Rounding(Mode mode, Money multiple) {

    public enum Mode {
        /** The exact amount (to the cent) is used. */
        NONE,
        DOWN,
        UP
    }

    public static final Rounding NONE = new Rounding(Mode.NONE, Money.fromCents(100));

    public Rounding {
        Objects.requireNonNull(mode, "mode");
        Objects.requireNonNull(multiple, "multiple");
        if (mode != Mode.NONE && multiple.amount().signum() == 0) {
            throw new BusinessRuleException("El múltiplo de redondeo debe ser mayor a 0");
        }
    }

    public Money apply(Money exact) {
        if (mode == Mode.NONE) {
            return exact;
        }
        RoundingMode direction = mode == Mode.DOWN ? RoundingMode.FLOOR : RoundingMode.CEILING;
        BigDecimal times = exact.amount().divide(multiple.amount(), 0, direction);
        return new Money(times.multiply(multiple.amount()));
    }

    public Price price(Money exact) {
        return new Price(exact, apply(exact));
    }
}
