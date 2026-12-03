package co.posgomez.application.cash;

import co.posgomez.application.Page;
import co.posgomez.application.ChangeLog;
import co.posgomez.application.NotFoundException;
import co.posgomez.application.OperatingPoint;
import co.posgomez.application.purchase.PurchasePorts;
import co.posgomez.application.security.AuditLog;
import co.posgomez.domain.cash.CashMovement;
import co.posgomez.domain.cash.Shift;
import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.common.Money;
import co.posgomez.domain.security.Permission;
import co.posgomez.domain.security.Scope;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

/**
 * Cash shifts (cash only in phase 1): open with a float, manual inflows and outflows, and close with a cash
 * count. There is at most one open shift per station (or one web shift per branch in the cloud).
 */
public class ShiftService {

    private final PurchasePorts.ShiftRepository shifts;
    private final PurchasePorts.CashMovementRepository cash;
    private final OperatingPoint operatingPoint;
    private final AuditLog audit;
    private final ChangeLog changes;
    private final Clock clock;

    public ShiftService(PurchasePorts.ShiftRepository shifts, PurchasePorts.CashMovementRepository cash,
                        OperatingPoint operatingPoint, AuditLog audit, ChangeLog changes, Clock clock) {
        this.shifts = shifts;
        this.cash = cash;
        this.operatingPoint = operatingPoint;
        this.audit = audit;
        this.changes = changes;
        this.clock = clock;
    }

    public record Summary(Shift shift, List<CashMovement> movements, Money expectedCash) {
    }

    public Summary open(Scope who, UUID requestedBranch, Money openingCash) {
        who.require(Permission.OPERATE);
        OperatingPoint.Location where = operatingPoint.locate(who, requestedBranch);
        if (shifts.openFor(where.branchId(), where.stationId()).isPresent()) {
            throw new BusinessRuleException("Ya hay un turno abierto en esta caja");
        }
        Shift shift = Shift.open(where.branchId(), where.stationId(), openingCash, who.userId(), clock.instant());
        shifts.save(shift);
        changes.changed(ChangeLog.Entity.SHIFT, shift.id(), shift.branchId());
        audit.record(who, shift.branchId(), "OPEN_SHIFT", "shift", shift.id(), "Base $" + openingCash.amount());
        return new Summary(shift, List.of(), openingCash);
    }

    public Summary current(Scope who, UUID requestedBranch) {
        Shift shift = requireOpen(who, requestedBranch);
        List<CashMovement> movements = cash.byShift(shift.id());
        return new Summary(shift, movements, CashMovement.expectedCash(shift, movements));
    }

    /** Manual movement: CASH_IN (for example, cash from the bank) or CASH_OUT (an expense or a deposit). */
    public CashMovement move(Scope who, UUID requestedBranch, CashMovement.Type type, Money amount, String note) {
        if (type != CashMovement.Type.CASH_IN && type != CashMovement.Type.CASH_OUT) {
            throw new BusinessRuleException("Solo se registran a mano entradas o salidas de efectivo");
        }
        if (note == null || note.isBlank()) {
            throw new BusinessRuleException("El movimiento de caja necesita una nota");
        }
        Shift shift = requireOpen(who, requestedBranch);
        if (!type.inflow()) {
            CashMovement.requireCashFor(shift, cash.byShift(shift.id()), amount);
        }
        CashMovement movement = CashMovement.of(shift, type, amount, null, note, who.userId(), clock.instant());
        cash.save(movement);
        changes.changed(ChangeLog.Entity.CASH_MOVEMENT, movement.id(), movement.branchId());
        audit.record(who, shift.branchId(), type.name(), "cash_movement", movement.id(), "$" + amount.amount() + " " + note);
        return movement;
    }

    public Summary close(Scope who, UUID requestedBranch, Money counted) {
        Shift shift = requireOpen(who, requestedBranch);
        List<CashMovement> movements = cash.byShift(shift.id());
        Money expected = CashMovement.expectedCash(shift, movements);
        Shift closed = shift.close(expected, counted, who.userId(), clock.instant());
        shifts.save(closed);
        changes.changed(ChangeLog.Entity.SHIFT, closed.id(), closed.branchId());
        audit.record(who, closed.branchId(), "CLOSE_SHIFT", "shift", closed.id(), "Esperado $" + expected.amount()
                + ", contado $" + counted.amount() + ", diferencia $" + closed.difference());
        return new Summary(closed, movements, expected);
    }

    /**
     * Shift history (open and closed) with the cash count of each one.
     *
     * @param branchId only for the owner: null for every branch
     */
    public List<Summary> history(Scope who, UUID branchId, int limit) {
        return history(who, branchId, 0, limit);
    }

    /** Newest first, a page at a time (up to 200 per page). */
    public List<Summary> history(Scope who, UUID branchId, int page, int size) {
        who.require(Permission.VIEW_REPORTS);
        UUID branch = who.allBranches() ? branchId : who.branchId().orElseThrow();
        if (branch != null) {
            who.requireBranch(branch);
        }
        return shifts.latest(branch, Page.of(page, size, 200)).stream().map(this::summary).toList();
    }

    /** One shift with all its movements. */
    public Summary get(Scope who, UUID shiftId) {
        who.require(Permission.VIEW_REPORTS);
        Shift shift = shifts.byId(shiftId).orElseThrow(() -> new NotFoundException("No existe el turno"));
        who.requireBranch(shift.branchId());
        return summary(shift);
    }

    private Summary summary(Shift shift) {
        List<CashMovement> movements = cash.byShift(shift.id());
        return new Summary(shift, movements, shift.isOpen() ? CashMovement.expectedCash(shift, movements)
                : shift.expectedCash());
    }

    /** Open shift of the place where the user operates; fails if there is none. */
    public Shift requireOpen(Scope who, UUID requestedBranch) {
        who.require(Permission.OPERATE);
        OperatingPoint.Location where = operatingPoint.locate(who, requestedBranch);
        return shifts.openFor(where.branchId(), where.stationId())
                .orElseThrow(() -> new BusinessRuleException("No hay un turno abierto: abre el turno antes de operar"));
    }
}
