package co.posgomez.domain.gold;

import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.common.Ids;
import co.posgomez.domain.common.Money;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Price at which the business buys one gram of a karat. Never modified: every change is a new rate and the
 * current one is the latest, so the full history is kept.
 *
 * @param pricePerGram exact (to the cent) and rounded according to the rate rounding setting
 * @param quoteId      reference quote it came from; null when set manually
 * @param margin       margin percentage applied by the auto-calculation; null when set manually
 */
public record BuyRate(UUID id, UUID karatId, Price pricePerGram, Instant effectiveFrom, String source,
                      UUID responsibleId, UUID quoteId, BigDecimal margin) {

    public BuyRate {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(karatId, "karatId");
        Objects.requireNonNull(pricePerGram, "pricePerGram");
        Objects.requireNonNull(effectiveFrom, "effectiveFrom");
        if (pricePerGram.rounded().amount().signum() == 0) {
            throw new BusinessRuleException("El precio de compra del gramo debe ser mayor a 0");
        }
        source = source == null || source.isBlank() ? "Manual" : source.strip();
    }

    public static BuyRate manual(UUID karatId, Money exact, Rounding rounding, String source, Instant now,
                                 UUID responsibleId) {
        return new BuyRate(Ids.next(), karatId, rounding.price(exact), now, source, responsibleId, null, null);
    }

    /** Price paid per gram: the rounded one. */
    public Money price() {
        return pricePerGram.rounded();
    }

    public Duration age(Instant now) {
        return Duration.between(effectiveFrom, now);
    }
}
