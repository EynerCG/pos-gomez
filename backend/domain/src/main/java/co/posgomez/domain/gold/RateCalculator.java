package co.posgomez.domain.gold;

import co.posgomez.domain.common.Grams;
import co.posgomez.domain.common.Ids;
import co.posgomez.domain.common.Money;

import java.math.BigDecimal;
import java.math.MathContext;
import java.time.Instant;
import java.util.UUID;

/**
 * Gold price calculations. They live in the domain (not in the UI) so the cloud and the station give exactly
 * the same result, without floating-point errors.
 */
public final class RateCalculator {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private RateCalculator() {
    }

    /** Exact buy price of one gram of a karat: fine gram × purity × (1 − margin ÷ 100). */
    public static Money exactPricePerGram(Money fineGramPrice, Karat karat, BigDecimal margin) {
        BigDecimal marginFactor = BigDecimal.ONE.subtract(margin.divide(HUNDRED, MathContext.DECIMAL64));
        return new Money(fineGramPrice.amount().multiply(karat.purity().factor()).multiply(marginFactor));
    }

    /** Rate of a karat calculated from the reference quote, with the configured rounding. */
    public static BuyRate autoCalculate(ReferenceQuote quote, Karat karat, BigDecimal margin, Rounding rounding,
                                        Instant now, UUID responsibleId) {
        Money exact = exactPricePerGram(quote.fineGramPrice(), karat, margin);
        return new BuyRate(Ids.next(), karat.id(), rounding.price(exact), now, quote.source(), responsibleId,
                quote.id(), margin);
    }

    /**
     * Amount to pay for a weight of gold of a karat: grams × price per gram (already rounded in the rate),
     * then the total rounding.
     */
    public static Price purchaseValue(BuyRate rate, Grams grams, Rounding totalRounding) {
        Money exact = new Money(rate.price().amount().multiply(grams.value()));
        return totalRounding.price(exact);
    }
}
