package co.posgomez.application.purchase;

import co.posgomez.application.OperatingPoint;
import co.posgomez.application.security.AuditLog;
import co.posgomez.application.smelting.SmeltingService;
import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.security.Permission;
import co.posgomez.domain.security.Scope;

import java.util.UUID;

/**
 * Receipt numbering of the place where the user operates (a station or the web). Only the owner changes it.
 * <ul>
 *   <li>Set the next number: to continue from paper receipt books. It only moves forward, so a number already
 *       handed out is never repeated.</li>
 *   <li>Repair: raises the counters to the highest number actually stored, for example after restoring an old
 *       backup of the station.</li>
 * </ul>
 */
public class NumberingService {

    private final PurchasePorts.ReceiptNumbers numbers;
    private final PurchasePorts.PurchaseRepository purchases;
    private final SmeltingService.SmeltingRepository lots;
    private final OperatingPoint operatingPoint;
    private final AuditLog audit;

    public NumberingService(PurchasePorts.ReceiptNumbers numbers, PurchasePorts.PurchaseRepository purchases,
                            SmeltingService.SmeltingRepository lots, OperatingPoint operatingPoint, AuditLog audit) {
        this.numbers = numbers;
        this.purchases = purchases;
        this.lots = lots;
        this.operatingPoint = operatingPoint;
        this.audit = audit;
    }

    /**
     * @param nextPurchase next purchase number to hand out
     * @param nextLot      next lot number to hand out
     */
    public record Status(String prefix, long nextPurchase, long nextLot) {
    }

    public Status status(Scope who, UUID requestedBranch) {
        who.require(Permission.MANAGE_SYSTEM);
        String prefix = operatingPoint.locate(who, requestedBranch).prefix();
        return new Status(prefix, numbers.last(prefix) + 1, numbers.last(prefix + "L") + 1);
    }

    public Status setNextPurchaseNumber(Scope who, UUID requestedBranch, long next) {
        who.require(Permission.MANAGE_SYSTEM);
        String prefix = operatingPoint.locate(who, requestedBranch).prefix();
        long last = numbers.last(prefix);
        if (next <= last) {
            throw new BusinessRuleException("El número " + next + " ya se usó: el siguiente debe ser mayor a " + last);
        }
        numbers.setLast(prefix, next - 1);
        audit.record(who, null, "SET_RECEIPT_NUMBER", "receipt_sequence", null,
                prefix + ": siguiente comprobante " + next + " (antes " + (last + 1) + ")");
        return status(who, requestedBranch);
    }

    /** Never lowers a counter: it only raises it when stored numbers are ahead of it. */
    public Status repair(Scope who, UUID requestedBranch) {
        who.require(Permission.MANAGE_SYSTEM);
        String prefix = operatingPoint.locate(who, requestedBranch).prefix();
        long purchaseMax = purchases.highestNumber(prefix);
        long lotMax = lots.highestNumber(prefix + "-L");
        StringBuilder detail = new StringBuilder(prefix + ": ");
        if (purchaseMax > numbers.last(prefix)) {
            detail.append("compras ").append(numbers.last(prefix)).append(" → ").append(purchaseMax).append(". ");
            numbers.setLast(prefix, purchaseMax);
        }
        if (lotMax > numbers.last(prefix + "L")) {
            detail.append("lotes ").append(numbers.last(prefix + "L")).append(" → ").append(lotMax).append(". ");
            numbers.setLast(prefix + "L", lotMax);
        }
        audit.record(who, null, "REPAIR_RECEIPT_NUMBERS", "receipt_sequence", null, detail.toString().strip());
        return status(who, requestedBranch);
    }
}
