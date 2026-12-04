package co.posgomez.domain.smelting;

import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.common.Grams;
import co.posgomez.domain.common.Ids;
import co.posgomez.domain.common.Money;
import co.posgomez.domain.common.Purity;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Crucible lot (lote de crisol): purchased items are smelted together, the resulting grain is weighed,
 * optionally assayed, and sold to a refinery or trading company (fundidora o C.I.).
 * Flow: IN_CRUCIBLE → SMELTED → (ASSAYED) → SOLD. A lot still in the crucible can be cancelled (CANCELLED):
 * its items go back to the vault.
 *
 * @param grainGrams    weight of the grain or bar obtained; null until smelted
 * @param assayedPurity purity reported by the laboratory or the refinery; null until assayed
 * @param cancellation  who cancelled it, when and why; null unless CANCELLED
 */
public record SmeltingLot(UUID id, String number, UUID branchId, UUID stationId, List<Input> inputs, Status status,
                          UUID createdBy, Instant createdAt, Grams grainGrams, Instant smeltedAt, Purity assayedPurity,
                          String assaySource, Sale sale, String notes, Cancellation cancellation) {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    /** Crucible loss (%) above which the grain weight must be confirmed: a real melt rarely loses this much. */
    public static final BigDecimal SUSPICIOUS_LOSS = BigDecimal.TEN;

    public enum Status {
        IN_CRUCIBLE,
        SMELTED,
        ASSAYED,
        SOLD,
        CANCELLED
    }

    public record Cancellation(String reason, Instant at, UUID by) {
        public Cancellation {
            if (reason == null || reason.isBlank()) {
                throw new BusinessRuleException("Anular un lote exige un motivo");
            }
            reason = reason.strip();
            Objects.requireNonNull(at, "at");
        }
    }

    /** One purchased item that goes into the crucible, with what it weighed and what it cost. */
    public record Input(UUID purchaseLineId, UUID purchaseId, UUID karatId, Purity purity, Grams netGrams,
                        Grams fineGrams, Money cost) {
        public Input {
            Objects.requireNonNull(purchaseLineId, "purchaseLineId");
            Objects.requireNonNull(purchaseId, "purchaseId");
            Objects.requireNonNull(karatId, "karatId");
            Objects.requireNonNull(purity, "purity");
            Objects.requireNonNull(netGrams, "netGrams");
            Objects.requireNonNull(fineGrams, "fineGrams");
            Objects.requireNonNull(cost, "cost");
        }
    }

    /**
     * Settlement of the refinery.
     *
     * @param fineGramsSettled fine grams the refinery recognizes
     * @param deductions       refining fees and other discounts
     * @param amountReceived   fine grams × price − deductions
     */
    public record Sale(String buyer, String buyerTaxId, Grams fineGramsSettled, Money pricePerFineGram,
                       Money deductions, Money amountReceived, Instant soldAt, UUID soldBy) {
        public Sale {
            if (buyer == null || buyer.isBlank()) {
                throw new BusinessRuleException("Indica a quién se vende el lote (fundidora o C.I.)");
            }
            buyer = buyer.strip();
            buyerTaxId = buyerTaxId == null ? "" : buyerTaxId.strip();
            Objects.requireNonNull(fineGramsSettled, "fineGramsSettled");
            Objects.requireNonNull(pricePerFineGram, "pricePerFineGram");
            Objects.requireNonNull(deductions, "deductions");
            Objects.requireNonNull(amountReceived, "amountReceived");
            Objects.requireNonNull(soldAt, "soldAt");
        }

        public static Sale settle(String buyer, String buyerTaxId, Grams fineGrams, Money pricePerFineGram,
                                  Money deductions, Instant at, UUID by) {
            Money gross = new Money(fineGrams.value().multiply(pricePerFineGram.amount()));
            if (deductions.isGreaterThan(gross)) {
                throw new BusinessRuleException("Los descuentos no pueden superar el valor del oro");
            }
            Money received = new Money(gross.amount().subtract(deductions.amount()));
            return new Sale(buyer, buyerTaxId, fineGrams, pricePerFineGram, deductions, received, at, by);
        }
    }

    public SmeltingLot {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(number, "number");
        Objects.requireNonNull(branchId, "branchId");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(createdAt, "createdAt");
        if (inputs == null || inputs.isEmpty()) {
            throw new BusinessRuleException("El lote necesita al menos una pieza comprada");
        }
        inputs = List.copyOf(inputs);
        notes = notes == null ? "" : notes.strip();
    }

    public static SmeltingLot create(String number, UUID branchId, UUID stationId, List<Input> inputs, String notes,
                                     UUID by, Instant now) {
        return new SmeltingLot(Ids.next(), number, branchId, stationId, inputs, Status.IN_CRUCIBLE, by, now, null, null,
                null, null, null, notes, null);
    }

    // ---------- Totals ----------

    public Grams inputNetGrams() {
        return new Grams(inputs.stream().map(i -> i.netGrams().value()).reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    /** Fine grams estimated from the declared purities of the items. */
    public Grams estimatedFineGrams() {
        return new Grams(inputs.stream().map(i -> i.fineGrams().value()).reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    /** What the business paid for the gold that went into the crucible. */
    public Money cost() {
        return inputs.stream().map(Input::cost).reduce(Money.ZERO, Money::plus);
    }

    /** Crucible loss in grams: weight that went in minus the grain. Null until smelted. */
    public BigDecimal lossGrams() {
        return grainGrams == null ? null : inputNetGrams().value().subtract(grainGrams.value());
    }

    /** Crucible loss as a percentage of the weight that went in. Null until smelted. */
    public BigDecimal lossPercent() {
        return grainGrams == null ? null
                : lossGrams().multiply(HUNDRED).divide(inputNetGrams().value(), 2, RoundingMode.HALF_UP);
    }

    public boolean lossAboveTolerance(BigDecimal tolerance) {
        return grainGrams != null && lossPercent().compareTo(tolerance) > 0;
    }

    /**
     * Real fine grams once assayed (grain × assayed purity); otherwise the estimate, which can never be more than the
     * grain that came out of the crucible.
     */
    public Grams fineGrams() {
        if (grainGrams != null && assayedPurity != null) {
            return new Grams(grainGrams.value().multiply(assayedPurity.factor(), MathContext.DECIMAL64));
        }
        Grams estimate = estimatedFineGrams();
        return grainGrams != null && grainGrams.value().compareTo(estimate.value()) < 0 ? grainGrams : estimate;
    }

    /** Amount received minus the cost. Null until sold. */
    public BigDecimal profit() {
        return sale == null ? null : sale.amountReceived().amount().subtract(cost().amount());
    }

    // ---------- Steps ----------

    public SmeltingLot smelted(Grams grain, Instant at) {
        return smelted(grain, at, false);
    }

    /**
     * @param confirmHighLoss the person checked the scale: a loss above {@link #SUSPICIOUS_LOSS} % is almost always a
     *                        typing mistake, so it is only accepted when confirmed
     */
    public SmeltingLot smelted(Grams grain, Instant at, boolean confirmHighLoss) {
        if (status != Status.IN_CRUCIBLE) {
            throw new BusinessRuleException("El lote " + number + " ya se fundió");
        }
        checkGrain(grain, confirmHighLoss);
        return new SmeltingLot(id, number, branchId, stationId, inputs, Status.SMELTED, createdBy, createdAt, grain, at,
                null, null, null, notes, null);
    }

    /** Fixes a grain weight typed wrong, only while the lot is smelted and not yet assayed or sold. */
    public SmeltingLot grainCorrected(Grams grain, boolean confirmHighLoss) {
        if (status != Status.SMELTED) {
            throw new BusinessRuleException("Solo se corrige el grano de un lote fundido, antes del ensayo y la venta");
        }
        checkGrain(grain, confirmHighLoss);
        return new SmeltingLot(id, number, branchId, stationId, inputs, Status.SMELTED, createdBy, createdAt, grain,
                smeltedAt, null, null, null, notes, null);
    }

    private void checkGrain(Grams grain, boolean confirmHighLoss) {
        BigDecimal in = inputNetGrams().value();
        if (grain.value().compareTo(in) > 0) {
            throw new BusinessRuleException("La granalla no puede pesar más de lo que entró al crisol");
        }
        BigDecimal loss = in.subtract(grain.value()).multiply(HUNDRED).divide(in, 2, RoundingMode.HALF_UP);
        if (loss.compareTo(SUSPICIOUS_LOSS) > 0 && !confirmHighLoss) {
            throw new BusinessRuleException("La merma sería de " + loss.stripTrailingZeros().toPlainString()
                    + " %. Revisa el peso del grano; si está bien, confírmalo");
        }
    }

    public SmeltingLot assayed(Purity purity, String source) {
        if (status != Status.SMELTED && status != Status.ASSAYED) {
            throw new BusinessRuleException("Solo se ensaya un lote fundido y sin vender");
        }
        return new SmeltingLot(id, number, branchId, stationId, inputs, Status.ASSAYED, createdBy, createdAt, grainGrams,
                smeltedAt, purity, source == null ? "" : source.strip(), null, notes, null);
    }

    public SmeltingLot sold(Sale settlement) {
        if (status != Status.SMELTED && status != Status.ASSAYED) {
            throw new BusinessRuleException("Solo se vende un lote fundido y sin vender");
        }
        return new SmeltingLot(id, number, branchId, stationId, inputs, Status.SOLD, createdBy, createdAt, grainGrams,
                smeltedAt, assayedPurity, assaySource, settlement, notes, null);
    }

    /** Only before smelting: once smelted, the items no longer exist as they were bought. */
    public SmeltingLot cancelled(String reason, UUID by, Instant at) {
        if (status != Status.IN_CRUCIBLE) {
            throw new BusinessRuleException("Solo se anula un lote que aún no se ha fundido");
        }
        return new SmeltingLot(id, number, branchId, stationId, inputs, Status.CANCELLED, createdBy, createdAt, null, null,
                null, null, null, notes, new Cancellation(reason, at, by));
    }
}
