package co.posgomez.domain.common;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/** Weight in grams with milligram precision (3 decimals). Stored as milligrams (ADR-004). */
public record Grams(BigDecimal value) {

    public Grams {
        Objects.requireNonNull(value, "value");
        if (value.signum() <= 0) {
            throw new BusinessRuleException("El peso debe ser mayor a 0 gramos");
        }
        value = value.setScale(3, RoundingMode.HALF_UP);
    }

    public static Grams of(String value) {
        return new Grams(new BigDecimal(value));
    }

    public static Grams fromMilligrams(long milligrams) {
        return new Grams(BigDecimal.valueOf(milligrams, 3));
    }

    public long milligrams() {
        return value.movePointRight(3).longValueExact();
    }
}
