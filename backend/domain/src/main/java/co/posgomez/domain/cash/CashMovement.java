package co.posgomez.domain.cash;

import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.common.Ids;
import co.posgomez.domain.common.Money;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Cash that enters or leaves a shift. Never edited: a mistake is corrected with another movement.
 *
 * @param reference purchase that caused it; null for manual movements
 */
public record CashMovement(UUID id, UUID shiftId, UUID branchId, Type type, Money amount, UUID reference,
                           String note, UUID createdBy, Instant createdAt) {

    public enum Type {
        /** Cash paid to a seller. */
        PURCHASE_PAYMENT(false),
        /** Cash returned to the drawer when a purchase is voided. */
        PURCHASE_VOID_RETURN(true),
        /** Manual inflow, for example cash brought from the bank. */
        CASH_IN(true),
        /** Manual outflow, for example an expense or a deposit to the bank. */
        CASH_OUT(false);

        private final boolean inflow;

        Type(boolean inflow) {
            this.inflow = inflow;
        }

        public boolean inflow() {
            return inflow;
        }
    }

    public CashMovement {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(shiftId, "shiftId");
        Objects.requireNonNull(branchId, "branchId");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(createdAt, "createdAt");
        if (amount.amount().signum() == 0) {
            throw new BusinessRuleException("El valor del movimiento de caja debe ser mayor a 0");
        }
        note = note == null ? "" : note.strip();
    }

    public static CashMovement of(Shift shift, Type type, Money amount, UUID reference, String note, UUID by,
                                  Instant at) {
        return new CashMovement(Ids.next(), shift.id(), shift.branchId(), type, amount, reference, note, by, at);
    }

    /** Positive for inflows, negative for outflows. */
    public BigDecimal signedAmount() {
        return type.inflow() ? amount.amount() : amount.amount().negate();
    }

    /** Cash that should be in the drawer: opening + the signed movements. Never negative. */
    public static Money expectedCash(Shift shift, List<CashMovement> movements) {
        BigDecimal total = shift.openingCash().amount();
        for (CashMovement m : movements) {
            total = total.add(m.signedAmount());
        }
        return total.signum() < 0 ? Money.ZERO : new Money(total);
    }

    /** Fails when an outflow would leave the drawer with less than zero. */
    public static void requireCashFor(Shift shift, List<CashMovement> movements, Money outflow) {
        BigDecimal available = shift.openingCash().amount();
        for (CashMovement m : movements) {
            available = available.add(m.signedAmount());
        }
        if (available.compareTo(outflow.amount()) < 0) {
            throw new BusinessRuleException("No hay suficiente efectivo en la caja: disponible $" + available.toPlainString()
                    + ", se necesitan $" + outflow.amount().toPlainString());
        }
    }
}
