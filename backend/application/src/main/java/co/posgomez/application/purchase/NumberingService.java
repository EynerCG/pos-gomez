package co.posgomez.application.purchase;

import co.posgomez.application.OperatingPoint;
import co.posgomez.application.gold.SettingsService;
import co.posgomez.application.security.AuditLog;
import co.posgomez.application.smelting.SmeltingService;
import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.security.Permission;
import co.posgomez.domain.security.Scope;

import java.time.Clock;
import java.util.UUID;

/**
 * Receipt numbering of the place where the user operates (a station or the web). Only the owner changes it.
 * <ul>
 *   <li>Set the next number: to continue from paper receipt books. It only moves forward, so a number already
 *       handed out is never repeated.</li>
 *   <li>Repair: raises the counters to the highest number actually stored, for example after restoring an old
 *       backup of the station.</li>
 *   <li>Purchases use the current {@link ReceiptSeries} (continuous, or of this year if the yearly numbering is
 *       on). Smelting lots always have one continuous series.</li>
 * </ul>
 */
public class NumberingService {

    private final PurchasePorts.ReceiptNumbers numbers;
    private final PurchasePorts.PurchaseRepository purchases;
    private final SmeltingService.SmeltingRepository lots;
    private final OperatingPoint operatingPoint;
    private final SettingsService settings;
    private final AuditLog audit;
    private final Clock clock;

    public NumberingService(PurchasePorts.ReceiptNumbers numbers, PurchasePorts.PurchaseRepository purchases,
                            SmeltingService.SmeltingRepository lots, OperatingPoint operatingPoint,
                            SettingsService settings, AuditLog audit, Clock clock) {
        this.numbers = numbers;
        this.purchases = purchases;
        this.lots = lots;
        this.operatingPoint = operatingPoint;
        this.settings = settings;
        this.audit = audit;
        this.clock = clock;
    }

    /**
     * @param series       current purchase series ("C1" or "C1-2027")
     * @param yearly       whether purchase numbers restart every year
     * @param nextPurchase next purchase number to hand out in that series
     * @param nextLot      next lot number to hand out
     */
    public record Status(String prefix, String series, boolean yearly, long nextPurchase, long nextLot) {
    }

    public Status status(Scope who, UUID requestedBranch) {
        who.require(Permission.MANAGE_SYSTEM);
        String prefix = operatingPoint.locate(who, requestedBranch).prefix();
        boolean yearly = settings.get().yearlyNumbering();
        String series = ReceiptSeries.of(prefix, yearly, clock);
        return new Status(prefix, series, yearly, numbers.last(series) + 1, numbers.last(prefix + "L") + 1);
    }

    public Status setNextPurchaseNumber(Scope who, UUID requestedBranch, long next) {
        who.require(Permission.MANAGE_SYSTEM);
        String series = series(who, requestedBranch);
        long last = numbers.last(series);
        if (next <= last) {
            throw new BusinessRuleException("El número " + next + " ya se usó: el siguiente debe ser mayor a " + last);
        }
        numbers.setLast(series, next - 1);
        audit.record(who, null, "SET_RECEIPT_NUMBER", "receipt_sequence", null,
                series + ": siguiente comprobante " + next + " (antes " + (last + 1) + ")");
        return status(who, requestedBranch);
    }

    /** Never lowers a counter: it only raises it when stored numbers are ahead of it. */
    public Status repair(Scope who, UUID requestedBranch) {
        who.require(Permission.MANAGE_SYSTEM);
        String prefix = operatingPoint.locate(who, requestedBranch).prefix();
        String series = series(who, requestedBranch);
        long purchaseMax = purchases.highestNumber(series);
        long lotMax = lots.highestNumber(prefix + "-L");
        StringBuilder detail = new StringBuilder(series + ": ");
        if (purchaseMax > numbers.last(series)) {
            detail.append("compras ").append(numbers.last(series)).append(" → ").append(purchaseMax).append(". ");
            numbers.setLast(series, purchaseMax);
        }
        if (lotMax > numbers.last(prefix + "L")) {
            detail.append("lotes ").append(numbers.last(prefix + "L")).append(" → ").append(lotMax).append(". ");
            numbers.setLast(prefix + "L", lotMax);
        }
        audit.record(who, null, "REPAIR_RECEIPT_NUMBERS", "receipt_sequence", null, detail.toString().strip());
        return status(who, requestedBranch);
    }

    private String series(Scope who, UUID requestedBranch) {
        String prefix = operatingPoint.locate(who, requestedBranch).prefix();
        return ReceiptSeries.of(prefix, settings.get().yearlyNumbering(), clock);
    }
}
