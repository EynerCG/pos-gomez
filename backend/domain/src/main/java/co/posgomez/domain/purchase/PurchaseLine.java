package co.posgomez.domain.purchase;

import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.common.Grams;
import co.posgomez.domain.common.Ids;
import co.posgomez.domain.common.Money;
import co.posgomez.domain.common.Purity;
import co.posgomez.domain.common.WeightUnit;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Objects;
import java.util.UUID;

/**
 * One item of a purchase (a ring, a chain, mine gold…). The price per gram of the rate is frozen at the
 * moment of buying, together with the price actually agreed.
 *
 * @param goldType          what was bought: loose gold or scrap (the usual case), jewelry or mine gold
 * @param pieces            number of pieces, only for jewelry (for example "3 rings"); null for loose gold
 * @param karatCode         copied so the receipt and reports do not depend on later karat changes
 * @param purity            declared purity, frozen
 * @param grossGrams        weight on the scale
 * @param deductionGrams    stones or impurities discounted from the weight (0 or more, less than the gross)
 * @param ratePricePerGram  current rate when buying (rounded rate price)
 * @param pricePerGram      price agreed with the seller (equal to the rate or adjusted)
 * @param weightUnit        unit in which the weight was entered (grams, castellanos, tomines…); weights are always
 *                          stored in grams
 * @param unitGrams         grams in one {@code weightUnit} when buying, frozen so the receipt does not change if the
 *                          equivalences are changed later
 * @param origin            base, quote and margin the price came from, and who changed it by hand and why; null in
 *                          lines bought before it was recorded
 */
public record PurchaseLine(UUID id, String description, GoldType goldType, Integer pieces, UUID karatId,
                           String karatCode, Purity purity, Grams grossGrams, BigDecimal deductionGrams,
                           Money ratePricePerGram, Money pricePerGram, WeightUnit weightUnit, BigDecimal unitGrams,
                           PriceOrigin origin) {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    /** How the gold arrives: loose (the usual case) or already smelted. */
    public enum GoldType {
        /** Loose gold or scrap (oro suelto, chatarra, joyas): the default. */
        LOOSE,
        /** Smelted gold (oro fundido): bars or buttons. */
        SMELTED
    }

    public PurchaseLine {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(karatId, "karatId");
        Objects.requireNonNull(purity, "purity");
        Objects.requireNonNull(grossGrams, "grossGrams");
        Objects.requireNonNull(ratePricePerGram, "ratePricePerGram");
        Objects.requireNonNull(pricePerGram, "pricePerGram");
        goldType = goldType == null ? GoldType.LOOSE : goldType;
        if (pieces != null && pieces < 1) {
            throw new BusinessRuleException("El número de piezas debe ser 1 o más");
        }
        description = description == null || description.isBlank() ? "Oro" : description.strip();
        karatCode = karatCode == null ? "" : karatCode;
        deductionGrams = (deductionGrams == null ? BigDecimal.ZERO : deductionGrams).setScale(3, RoundingMode.HALF_UP);
        if (deductionGrams.signum() < 0 || deductionGrams.compareTo(grossGrams.value()) >= 0) {
            throw new BusinessRuleException("El descuento por piedras o impurezas debe ser 0 o más y menor que el peso bruto");
        }
        weightUnit = weightUnit == null ? WeightUnit.GRAM : weightUnit;
        unitGrams = weightUnit == WeightUnit.GRAM || unitGrams == null ? BigDecimal.ONE : unitGrams;
        if (unitGrams.signum() <= 0) {
            throw new BusinessRuleException("La equivalencia en gramos de la unidad debe ser mayor a 0");
        }
        if (pricePerGram.amount().signum() == 0) {
            throw new BusinessRuleException("El precio por gramo debe ser mayor a 0");
        }
    }

    public static PurchaseLine create(String description, UUID karatId, String karatCode, Purity purity,
                                      Grams gross, BigDecimal deduction, Money ratePrice, Money agreedPrice) {
        return create(description, GoldType.LOOSE, null, karatId, karatCode, purity, gross, deduction, ratePrice,
                agreedPrice);
    }

    public static PurchaseLine create(String description, GoldType goldType, Integer pieces, UUID karatId,
                                      String karatCode, Purity purity, Grams gross, BigDecimal deduction, Money ratePrice,
                                      Money agreedPrice) {
        return create(description, goldType, pieces, karatId, karatCode, purity, gross, deduction, ratePrice,
                agreedPrice, WeightUnit.GRAM, BigDecimal.ONE);
    }

    /** @param gross already converted to grams; {@code unit} and {@code unitGrams} only record how it was entered */
    public static PurchaseLine create(String description, GoldType goldType, Integer pieces, UUID karatId,
                                      String karatCode, Purity purity, Grams gross, BigDecimal deduction, Money ratePrice,
                                      Money agreedPrice, WeightUnit unit, BigDecimal unitGrams) {
        return new PurchaseLine(Ids.next(), description, goldType, pieces, karatId, karatCode, purity, gross, deduction,
                ratePrice, agreedPrice == null ? ratePrice : agreedPrice, unit, unitGrams, null);
    }

    public PurchaseLine withOrigin(PriceOrigin priceOrigin) {
        return new PurchaseLine(id, description, goldType, pieces, karatId, karatCode, purity, grossGrams, deductionGrams,
                ratePricePerGram, pricePerGram, weightUnit, unitGrams, priceOrigin);
    }

    /** True when the agreed price is not the one of the base. */
    public boolean priceAdjusted() {
        return pricePerGram.amount().compareTo(ratePricePerGram.amount()) != 0;
    }

    /** Gross weight in the unit it was entered in (castellanos, tomines…), 3 decimals. */
    public BigDecimal grossInUnit() {
        return grossGrams.value().divide(unitGrams, 3, RoundingMode.HALF_UP);
    }

    /** Gold weight that is paid: gross minus the deduction. */
    public Grams netGrams() {
        return new Grams(grossGrams.value().subtract(deductionGrams));
    }

    /** Pure gold in the item: net × purity. This is what the ledger and the vault count. */
    public Grams fineGrams() {
        return new Grams(netGrams().value().multiply(purity.factor()));
    }

    /** Exact value of the line: net grams × agreed price. */
    public Money value() {
        return new Money(netGrams().value().multiply(pricePerGram.amount()));
    }

    /** How far the agreed price is from the rate, in percent (always positive). */
    public BigDecimal adjustmentPercent() {
        return pricePerGram.amount().subtract(ratePricePerGram.amount()).abs()
                .multiply(HUNDRED).divide(ratePricePerGram.amount(), MathContext.DECIMAL64);
    }
}
