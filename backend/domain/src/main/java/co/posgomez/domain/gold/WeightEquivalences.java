package co.posgomez.domain.gold;

import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.common.Grams;
import co.posgomez.domain.common.Money;
import co.posgomez.domain.common.WeightUnit;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Size in grams of the traditional Colombian gold units. The defaults are the ones Banco de la República
 * publishes with its daily gold price (castellano 4.6 g, tomín 0.575 g, real 0.287 g) plus the grano (1/12 tomín,
 * 0.048 g); the owner can change them
 * if the business or its buyers use other values. The troy ounce is exact and cannot be changed.
 */
public record WeightEquivalences(BigDecimal castellanoGrams, BigDecimal tominGrams, BigDecimal realGrams,
                                 BigDecimal grainGrams) {

    private static final BigDecimal MAX_UNIT_GRAMS = new BigDecimal("10");

    /** Grams in one troy ounce (exact by definition). */
    public static final BigDecimal TROY_OUNCE_GRAMS = ReferenceQuote.GRAMS_PER_TROY_OUNCE;

    public static final WeightEquivalences BANCO_DE_LA_REPUBLICA = new WeightEquivalences(new BigDecimal("4.6"),
            new BigDecimal("0.575"), new BigDecimal("0.287"), new BigDecimal("0.048"));

    public WeightEquivalences {
        castellanoGrams = positive(castellanoGrams, "del castellano");
        tominGrams = positive(tominGrams, "del tomín");
        realGrams = positive(realGrams, "del real");
        grainGrams = positive(grainGrams == null ? defaultGrain(tominGrams) : grainGrams, "del grano");
        if (!(grainGrams.compareTo(realGrams) < 0 && realGrams.compareTo(tominGrams) < 0
                && tominGrams.compareTo(castellanoGrams) < 0)) {
            throw new BusinessRuleException(
                    "El grano debe pesar menos que el real, el real menos que el tomín y el tomín menos que el castellano");
        }
    }

    /** Without a grano: 1/12 of the tomín. */
    public WeightEquivalences(BigDecimal castellanoGrams, BigDecimal tominGrams, BigDecimal realGrams) {
        this(castellanoGrams, tominGrams, realGrams, null);
    }

    private static BigDecimal defaultGrain(BigDecimal tominGrams) {
        return tominGrams == null ? null : tominGrams.divide(BigDecimal.valueOf(12), 3, RoundingMode.HALF_UP);
    }

    /** Grams in one unit. */
    public BigDecimal gramsPer(WeightUnit unit) {
        return switch (Objects.requireNonNull(unit, "unit")) {
            case GRAM -> BigDecimal.ONE;
            case CASTELLANO -> castellanoGrams;
            case TOMIN -> tominGrams;
            case REAL -> realGrams;
            case GRAIN -> grainGrams;
            case TROY_OUNCE -> TROY_OUNCE_GRAMS;
        };
    }

    /** A quantity in a unit, in grams to the milligram (half up). Null unit means grams. */
    public Grams toGrams(BigDecimal quantity, WeightUnit unit) {
        if (quantity == null) {
            throw new BusinessRuleException("Indica el peso");
        }
        WeightUnit u = unit == null ? WeightUnit.GRAM : unit;
        return new Grams(quantity.multiply(gramsPer(u)).setScale(3, RoundingMode.HALF_UP));
    }

    /** Grams expressed in another unit, with 3 decimals. */
    public BigDecimal fromGrams(BigDecimal grams, WeightUnit unit) {
        return grams.divide(gramsPer(unit), 3, RoundingMode.HALF_UP);
    }

    /** Price of one unit when one gram costs {@code pricePerGram}. */
    public Money pricePer(Money pricePerGram, WeightUnit unit) {
        return new Money(pricePerGram.amount().multiply(gramsPer(unit), MathContext.DECIMAL64));
    }

    /**
     * Weight in whole castellanos and tomines plus the rest in grams, as miners say it.
     * 6.325 g → 1 castellano, 3 tomines and 0 g; 2.5 g → 0 castellanos, 4 tomines and 0.2 g.
     */
    public Breakdown breakdown(Grams weight) {
        BigDecimal[] c = weight.value().divideAndRemainder(castellanoGrams);
        BigDecimal[] t = c[1].divideAndRemainder(tominGrams);
        return new Breakdown(c[0].intValueExact(), t[0].intValueExact(), t[1].setScale(3, RoundingMode.HALF_UP));
    }

    public record Breakdown(int castellanos, int tomines, BigDecimal restGrams) {

        /** For example "1 castellano 3 tomines + 0,150 g"; "0,300 g" when it is less than a tomín. */
        public String text() {
            List<String> parts = new ArrayList<>();
            if (castellanos > 0) {
                parts.add(castellanos + (castellanos == 1 ? " castellano" : " castellanos"));
            }
            if (tomines > 0) {
                parts.add(tomines + (tomines == 1 ? " tomín" : " tomines"));
            }
            DecimalFormat grams = new DecimalFormat("0.000", DecimalFormatSymbols.getInstance(Locale.forLanguageTag("es-CO")));
            if (parts.isEmpty()) {
                return grams.format(restGrams) + " g";
            }
            String text = String.join(" ", parts);
            return restGrams.signum() == 0 ? text : text + " + " + grams.format(restGrams) + " g";
        }
    }

    private static BigDecimal positive(BigDecimal value, String name) {
        if (value == null || value.signum() <= 0 || value.compareTo(MAX_UNIT_GRAMS) > 0) {
            throw new BusinessRuleException("El peso " + name + " debe ser mayor a 0 y de máximo 10 gramos");
        }
        return value.setScale(3, RoundingMode.HALF_UP);
    }
}
