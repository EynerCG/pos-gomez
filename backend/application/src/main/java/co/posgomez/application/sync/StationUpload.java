package co.posgomez.application.sync;

import co.posgomez.application.purchase.PurchasePorts;
import co.posgomez.domain.cash.CashMovement;
import co.posgomez.domain.cash.Shift;
import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.ledger.LedgerMovement;
import co.posgomez.domain.purchase.Purchase;
import co.posgomez.domain.purchase.Seller;
import co.posgomez.domain.security.Station;
import co.posgomez.domain.smelting.SmeltingLot;
import co.posgomez.application.smelting.SmeltingService;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * What a station uploads from its outbox (ADR-003). The station is the source of these facts: the cloud stores
 * them as they are, without recalculating, so both sides stay identical.
 */
public record StationUpload(List<Shift> shifts, List<Seller> sellers, List<Purchase> purchases,
                            List<CashMovement> cashMovements, List<LedgerMovement> ledgerMovements,
                            List<SmeltingLot> lots) {

    public StationUpload {
        shifts = shifts == null ? List.of() : List.copyOf(shifts);
        sellers = sellers == null ? List.of() : List.copyOf(sellers);
        purchases = purchases == null ? List.of() : List.copyOf(purchases);
        cashMovements = cashMovements == null ? List.of() : List.copyOf(cashMovements);
        ledgerMovements = ledgerMovements == null ? List.of() : List.copyOf(ledgerMovements);
        lots = lots == null ? List.of() : List.copyOf(lots);
    }

    public boolean isEmpty() {
        return shifts.isEmpty() && sellers.isEmpty() && purchases.isEmpty() && cashMovements.isEmpty()
                && ledgerMovements.isEmpty() && lots.isEmpty();
    }

    /**
     * In the cloud: stores what a station uploaded. Idempotent: uploading the same thing twice changes nothing.
     * Shifts and purchases change state (closed, voided) and are updated; movements are only inserted.
     */
    public static class Apply {

        private final PurchasePorts.ShiftRepository shifts;
        private final PurchasePorts.SellerRepository sellers;
        private final PurchasePorts.PurchaseRepository purchases;
        private final PurchasePorts.CashMovementRepository cash;
        private final PurchasePorts.LedgerRepository ledger;
        private final SmeltingService.SmeltingRepository lots;

        public Apply(PurchasePorts.ShiftRepository shifts, PurchasePorts.SellerRepository sellers,
                     PurchasePorts.PurchaseRepository purchases, PurchasePorts.CashMovementRepository cash,
                     PurchasePorts.LedgerRepository ledger, SmeltingService.SmeltingRepository lots) {
            this.lots = lots;
            this.shifts = shifts;
            this.sellers = sellers;
            this.purchases = purchases;
            this.cash = cash;
            this.ledger = ledger;
        }

        /** @return identifiers accepted; the station marks them as sent */
        public List<UUID> apply(Station station, StationUpload upload) {
            List<UUID> accepted = new ArrayList<>();
            for (Shift s : upload.shifts()) {
                requireOwnBranch(station, s.branchId());
                shifts.save(s);
                accepted.add(s.id());
            }
            for (Seller s : upload.sellers()) {
                if (sellers.byId(s.id()).isEmpty()) {
                    sellers.save(s);
                }
                accepted.add(s.id());
            }
            for (Purchase p : upload.purchases()) {
                requireOwnBranch(station, p.branchId());
                boolean voidedLater = purchases.byId(p.id())
                        .map(stored -> stored.status() == Purchase.Status.CONFIRMED && p.status() == Purchase.Status.VOIDED)
                        .orElse(true);
                if (voidedLater) {
                    purchases.save(p);
                }
                accepted.add(p.id());
            }
            for (CashMovement m : upload.cashMovements()) {
                requireOwnBranch(station, m.branchId());
                if (cash.byId(m.id()).isEmpty()) {
                    cash.save(m);
                }
                accepted.add(m.id());
            }
            for (SmeltingLot lot : upload.lots()) {
                requireOwnBranch(station, lot.branchId());
                lots.save(lot);
                purchases.assignToLot(lot.inputs().stream().map(SmeltingLot.Input::purchaseLineId).toList(), lot.id());
                accepted.add(lot.id());
            }
            for (LedgerMovement m : upload.ledgerMovements()) {
                requireOwnBranch(station, m.branchId());
                if (ledger.byId(m.id()).isEmpty()) {
                    ledger.save(m);
                }
                accepted.add(m.id());
            }
            return accepted;
        }

        private static void requireOwnBranch(Station station, UUID branchId) {
            if (!station.branchId().equals(branchId)) {
                throw new BusinessRuleException("La caja " + station.prefix() + " solo puede subir datos de su sede");
            }
        }
    }
}
