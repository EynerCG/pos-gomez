package co.posgomez.api.gold;

import co.posgomez.application.gold.RateService;
import co.posgomez.domain.common.Money;
import co.posgomez.domain.gold.BuyRate;
import co.posgomez.domain.gold.Price;
import co.posgomez.domain.gold.Rounding;
import co.posgomez.domain.gold.Settings;
import co.posgomez.domain.common.WeightUnit;
import co.posgomez.domain.gold.WeightEquivalences;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * JSON shapes of the gold API. Peso amounts are numbers with 2 decimals; every price shows the exact and the
 * rounded value (decision of 2026-12-01).
 */
public final class GoldViews {

    private GoldViews() {
    }

    public record PriceView(BigDecimal exact, BigDecimal rounded, BigDecimal difference) {
        public static PriceView of(Price p) {
            return new PriceView(p.exact().amount(), p.rounded().amount(), p.difference());
        }
    }

    public record RateView(UUID id, UUID karatId, PriceView pricePerGram, Instant effectiveFrom, String source,
                           UUID responsibleId, UUID quoteId, BigDecimal margin) {
        public static RateView of(BuyRate r) {
            return new RateView(r.id(), r.karatId(), PriceView.of(r.pricePerGram()), r.effectiveFrom(), r.source(),
                    r.responsibleId(), r.quoteId(), r.margin());
        }
    }

    /**
     * @param pricePerCastellano rounded price per gram × grams in a castellano; null without a rate
     * @param pricePerTomin      rounded price per gram × grams in a tomín; null without a rate
     */
    public record CurrentRateView(UUID karatId, String code, String name, int purityThousandths, RateView rate,
                                  boolean expired, BigDecimal pricePerCastellano, BigDecimal pricePerTomin) {
        public static CurrentRateView of(RateService.CurrentRate c, WeightEquivalences weights) {
            Money gram = c.rate() == null ? null : c.rate().price();
            return new CurrentRateView(c.karat().id(), c.karat().code(), c.karat().name(), c.karat().purity().thousandths(),
                    c.rate() == null ? null : RateView.of(c.rate()), c.expired(),
                    gram == null ? null : weights.pricePer(gram, WeightUnit.CASTELLANO).amount(),
                    gram == null ? null : weights.pricePer(gram, WeightUnit.TOMIN).amount());
        }
    }

    public record QuoteView(UUID karatId, String code, BigDecimal grams, PriceView pricePerGram, PriceView total,
                            boolean rateExpired) {
        public static QuoteView of(RateService.Quote q) {
            return new QuoteView(q.karat().id(), q.karat().code(), q.grams().value(), PriceView.of(q.rate().pricePerGram()),
                    PriceView.of(q.total()), q.rateExpired());
        }
    }

    public record RoundingView(@NotNull Rounding.Mode mode, @NotNull @PositiveOrZero BigDecimal multiple) {
        static RoundingView of(Rounding r) {
            return new RoundingView(r.mode(), r.multiple().amount());
        }

        Rounding toDomain() {
            return new Rounding(mode, Money.cop(multiple));
        }
    }

    public record CompanyView(String name, String taxId, String address, String phone) {
    }

    /**
     * @param grams       the quantity in grams; null without a quantity
     * @param inEachUnit  the same weight in every unit
     * @param breakdown   in whole castellanos and tomines plus the rest in grams
     */
    public record WeightConversionView(WeightsView equivalences, BigDecimal grams,
                                       java.util.Map<WeightUnit, BigDecimal> inEachUnit, String breakdown) {
        public static WeightConversionView of(WeightEquivalences w, BigDecimal quantity, WeightUnit unit) {
            if (quantity == null) {
                return new WeightConversionView(WeightsView.of(w), null, null, null);
            }
            co.posgomez.domain.common.Grams g = w.toGrams(quantity, unit);
            java.util.Map<WeightUnit, BigDecimal> each = new java.util.EnumMap<>(WeightUnit.class);
            for (WeightUnit u : WeightUnit.values()) {
                each.put(u, w.fromGrams(g.value(), u));
            }
            return new WeightConversionView(WeightsView.of(w), g.value(), each, w.breakdown(g).text());
        }
    }

    /** Grams in each traditional unit; the troy ounce is fixed (31.1034768 g). */
    public record WeightsView(@NotNull @Positive BigDecimal castellanoGrams, @NotNull @Positive BigDecimal tominGrams,
                              @NotNull @Positive BigDecimal realGrams, @Positive BigDecimal grainGrams,
                              BigDecimal troyOunceGrams) {
        public static WeightsView of(WeightEquivalences w) {
            return new WeightsView(w.castellanoGrams(), w.tominGrams(), w.realGrams(), w.grainGrams(),
                    WeightEquivalences.TROY_OUNCE_GRAMS);
        }

        WeightEquivalences toDomain() {
            return new WeightEquivalences(castellanoGrams, tominGrams, realGrams, grainGrams);
        }
    }

    /** @param maxRateAgeHours hours a rate may have before buying requires authorization */
    public record SettingsView(@NotNull @Valid RoundingView rateRounding,
                               @NotNull @Valid RoundingView totalRounding,
                               @NotNull @PositiveOrZero BigDecimal buyMargin,
                               @Positive int maxRateAgeHours,
                               @NotNull @PositiveOrZero BigDecimal maxAdjustment,
                               @NotNull @PositiveOrZero BigDecimal smeltingLossTolerance,
                               @NotNull CompanyView company,
                               Settings.ReceiptFormat receiptFormat,
                               Integer weightDecimals,
                               @Valid WeightsView weights,
                               Boolean yearlyNumbering,
                               Instant updatedAt) {

        public static SettingsView of(Settings s) {
            return new SettingsView(RoundingView.of(s.rateRounding()), RoundingView.of(s.totalRounding()), s.buyMargin(),
                    Math.toIntExact(s.maxRateAge().toHours()), s.maxAdjustment(), s.smeltingLossTolerance(),
                    new CompanyView(s.company().name(), s.company().taxId(), s.company().address(), s.company().phone()),
                    s.receiptFormat(), s.weightDecimals(), WeightsView.of(s.weights()), s.yearlyNumbering(), s.updatedAt());
        }

        public Settings toDomain(Instant now) {
            return new Settings(rateRounding.toDomain(), totalRounding.toDomain(), buyMargin,
                    Duration.ofHours(maxRateAgeHours), maxAdjustment, smeltingLossTolerance,
                    new Settings.CompanyInfo(company.name(), company.taxId(), company.address(), company.phone()),
                    receiptFormat, weightDecimals == null ? 3 : weightDecimals,
                    weights == null ? null : weights.toDomain(), Boolean.TRUE.equals(yearlyNumbering), now);
        }
    }
}
