package co.posgomez.domain.common;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Amount in Colombian pesos with cent precision (2 decimals). Never negative.
 * Stored as cents in the database (ADR-004), so there are no floating-point errors.
 */
public record Money(BigDecimal amount) {

    public static final Money ZERO = new Money(BigDecimal.ZERO);

    public Money {
        Objects.requireNonNull(amount, "amount");
        if (amount.signum() < 0) {
            throw new BusinessRuleException("Un valor en dinero no puede ser negativo");
        }
        amount = amount.setScale(2, RoundingMode.HALF_UP);
    }

    public static Money cop(String amount) {
        return new Money(new BigDecimal(amount));
    }

    public static Money cop(BigDecimal amount) {
        return new Money(amount);
    }

    public static Money fromCents(long cents) {
        return new Money(BigDecimal.valueOf(cents, 2));
    }

    public Money plus(Money other) {
        return new Money(amount.add(other.amount));
    }

    public Money times(BigDecimal factor) {
        return new Money(amount.multiply(factor));
    }

    public boolean isGreaterThan(Money other) {
        return amount.compareTo(other.amount) > 0;
    }

    public long cents() {
        return amount.movePointRight(2).longValueExact();
    }
}
