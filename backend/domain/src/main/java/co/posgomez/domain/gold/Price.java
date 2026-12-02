package co.posgomez.domain.gold;

import co.posgomez.domain.common.Money;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * An amount with its exact and rounded values. The difference is kept for the cash count.
 *
 * @param exact   calculated to the cent
 * @param rounded the one collected or paid (equal to exact when there is no rounding)
 */
public record Price(Money exact, Money rounded) {

    public Price {
        Objects.requireNonNull(exact, "exact");
        Objects.requireNonNull(rounded, "rounded");
    }

    /** Positive when rounded up, negative when rounded down. */
    public BigDecimal difference() {
        return rounded.amount().subtract(exact.amount());
    }
}
