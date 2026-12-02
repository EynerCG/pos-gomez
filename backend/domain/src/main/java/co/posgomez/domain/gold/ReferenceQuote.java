package co.posgomez.domain.gold;

import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.common.Ids;
import co.posgomez.domain.common.Money;

import java.math.BigDecimal;
import java.math.MathContext;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Reference price of one gram of fine (pure) gold in pesos, from which buy rates are calculated.
 * It comes from the market (USD per troy ounce and the TRM exchange rate) or is entered directly.
 *
 * @param usdPerOunce null when the gram price was entered directly
 * @param trm         Colombian official exchange rate; null when the gram price was entered directly
 */
public record ReferenceQuote(UUID id, Money fineGramPrice, BigDecimal usdPerOunce, BigDecimal trm, String source,
                             Instant quotedAt, UUID responsibleId) {

    /** Grams in one troy ounce (exact by definition). */
    public static final BigDecimal GRAMS_PER_TROY_OUNCE = new BigDecimal("31.1034768");

    public ReferenceQuote {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(fineGramPrice, "fineGramPrice");
        Objects.requireNonNull(quotedAt, "quotedAt");
        if (fineGramPrice.amount().signum() == 0) {
            throw new BusinessRuleException("El precio del gramo fino debe ser mayor a 0");
        }
        if ((usdPerOunce == null) != (trm == null)) {
            throw new IllegalArgumentException("usdPerOunce and trm go together");
        }
        source = source == null || source.isBlank() ? "Manual" : source.strip();
    }

    /** fine gram = USD per ounce × TRM ÷ 31.1034768. */
    public static ReferenceQuote fromMarket(BigDecimal usdPerOunce, BigDecimal trm, String source, Instant quotedAt,
                                            UUID responsibleId) {
        if (usdPerOunce == null || usdPerOunce.signum() <= 0 || trm == null || trm.signum() <= 0) {
            throw new BusinessRuleException("El precio por onza y la TRM deben ser mayores a 0");
        }
        BigDecimal gram = usdPerOunce.multiply(trm).divide(GRAMS_PER_TROY_OUNCE, MathContext.DECIMAL64);
        return new ReferenceQuote(Ids.next(), new Money(gram), usdPerOunce, trm, source, quotedAt, responsibleId);
    }

    public static ReferenceQuote direct(Money fineGramPrice, String source, Instant quotedAt, UUID responsibleId) {
        return new ReferenceQuote(Ids.next(), fineGramPrice, null, null, source, quotedAt, responsibleId);
    }
}
