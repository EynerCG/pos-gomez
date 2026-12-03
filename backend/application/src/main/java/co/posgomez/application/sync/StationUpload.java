package co.posgomez.application.sync;

import co.posgomez.application.ChangeLog;
import co.posgomez.application.purchase.PurchasePorts;
import co.posgomez.application.smelting.SmeltingService;
import co.posgomez.domain.cash.CashMovement;
import co.posgomez.domain.cash.Shift;
import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.ledger.LedgerMovement;
import co.posgomez.domain.purchase.Purchase;
import co.posgomez.domain.purchase.Seller;
import co.posgomez.domain.security.Station;
import co.posgomez.domain.smelting.SmeltingLot;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Facts done on a station: what it uploads from its outbox, and what it downloads from the other stations of its
 * branch (ADR-003). The station that did them is their source: they are stored as they are, without recalculating,
 * so every copy stays identical.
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

    /** A fact the cloud did not store, with the reason, so the station stops retrying it and shows it. */
    public record Rejection(UUID id, String reason) {
    }

    /** @param accepted stored now or already stored before; the station marks them as sent */
    public record Result(List<UUID> accepted, List<Rejection> rejected) {
    }

    /**
     * Stores facts. Idempotent: storing the same thing twice changes nothing. Shifts and purchases change state
     * (closed, voided) and are updated; movements are only inserted. A lot whose items are already in another lot
     * is rejected together with its ledger movements: the first lot to arrive wins.
     */
    public static class Apply {

        private final PurchasePorts.ShiftRepository shifts;
        private final PurchasePorts.SellerRepository sellers;
        private final PurchasePorts.PurchaseRepository purchases;
        private final PurchasePorts.CashMovementRepository cash;
        private final PurchasePorts.LedgerRepository ledger;
        private final SmeltingService.SmeltingRepository lots;
        private final ChangeFeed feed;

        /** @param feed records what was stored so other stations download it; null on the station */
        public Apply(PurchasePorts.ShiftRepository shifts, PurchasePorts.SellerRepository sellers,
                     PurchasePorts.PurchaseRepository purchases, PurchasePorts.CashMovementRepository cash,
                     PurchasePorts.LedgerRepository ledger, SmeltingService.SmeltingRepository lots, ChangeFeed feed) {
            this.shifts = shifts;
            this.sellers = sellers;
            this.purchases = purchases;
            this.cash = cash;
            this.ledger = ledger;
            this.lots = lots;
            this.feed = feed;
        }

        /** In the cloud: what a station uploaded. Every fact must belong to the station's branch. */
        public Result apply(Station station, StationUpload upload) {
            upload.shifts().forEach(s -> requireOwnBranch(station, s.branchId()));
            upload.purchases().forEach(p -> requireOwnBranch(station, p.branchId()));
            upload.cashMovements().forEach(m -> requireOwnBranch(station, m.branchId()));
            upload.ledgerMovements().forEach(m -> requireOwnBranch(station, m.branchId()));
            upload.lots().forEach(l -> requireOwnBranch(station, l.branchId()));
            return store(upload, station.id());
        }

        /** @param origin station that did these facts (the feed does not send them back to it); null if unknown */
        public Result store(StationUpload upload, UUID origin) {
            List<UUID> accepted = new ArrayList<>();
            List<Rejection> rejected = new ArrayList<>();
            for (Shift s : upload.shifts()) {
                shifts.save(s);
                stored(accepted, ChangeLog.Entity.SHIFT, s.id(), s.branchId(), origin);
            }
            for (Seller s : upload.sellers()) {
                // A corrected name or phone travels too: the last change wins.
                if (!sellers.byId(s.id()).map(s::equals).orElse(false)) {
                    sellers.save(s);
                    stored(accepted, ChangeLog.Entity.SELLER, s.id(), null, origin);
                } else {
                    accepted.add(s.id());
                }
            }
            for (Purchase incoming : upload.purchases()) {
                // A purchase made offline for a seller that was merged meanwhile goes to the surviving seller,
                // and goes back to every station (also the one that sent it) so they all agree.
                UUID survivor = survivorOf(incoming.sellerId());
                Purchase p = survivor.equals(incoming.sellerId()) ? incoming : incoming.withSeller(survivor);
                boolean remapped = p != incoming;
                Optional<Purchase> stored = purchases.byId(p.id());
                boolean voids = stored.isPresent() && stored.get().status() == Purchase.Status.CONFIRMED
                        && p.status() == Purchase.Status.VOIDED;
                boolean moved = stored.isPresent() && !stored.get().sellerId().equals(p.sellerId())
                        && survivorOf(stored.get().sellerId()).equals(p.sellerId());
                if (stored.isEmpty() || voids || moved) {
                    purchases.save(p);
                    stored(accepted, ChangeLog.Entity.PURCHASE, p.id(), p.branchId(), remapped ? null : origin);
                } else {
                    accepted.add(p.id());
                }
            }
            for (CashMovement m : upload.cashMovements()) {
                if (cash.byId(m.id()).isEmpty()) {
                    cash.save(m);
                    stored(accepted, ChangeLog.Entity.CASH_MOVEMENT, m.id(), m.branchId(), origin);
                } else {
                    accepted.add(m.id());
                }
            }
            Set<UUID> rejectedLots = new HashSet<>();
            for (SmeltingLot lot : upload.lots()) {
                if (lot.status() == SmeltingLot.Status.CANCELLED) {
                    lots.save(lot);
                    purchases.releaseFromLot(lot.inputs().stream().map(SmeltingLot.Input::purchaseLineId).toList(),
                            lot.id());
                    stored(accepted, ChangeLog.Entity.SMELTING_LOT, lot.id(), lot.branchId(), origin);
                    continue;
                }
                boolean taken = lot.inputs().stream().anyMatch(i -> purchases.lotOfLine(i.purchaseLineId())
                        .filter(other -> !other.equals(lot.id())).isPresent());
                if (taken) {
                    rejectedLots.add(lot.id());
                    rejected.add(new Rejection(lot.id(), "Una de sus piezas ya está en otro lote de fundición"));
                    continue;
                }
                lots.save(lot);
                purchases.assignToLot(lot.inputs().stream().map(SmeltingLot.Input::purchaseLineId).toList(), lot.id());
                stored(accepted, ChangeLog.Entity.SMELTING_LOT, lot.id(), lot.branchId(), origin);
            }
            for (LedgerMovement m : upload.ledgerMovements()) {
                if (rejectedLots.contains(m.documentId())) {
                    rejected.add(new Rejection(m.id(), "Su lote de fundición fue rechazado"));
                } else if (ledger.byId(m.id()).isEmpty()) {
                    ledger.save(m);
                    stored(accepted, ChangeLog.Entity.LEDGER_MOVEMENT, m.id(), m.branchId(), origin);
                } else {
                    accepted.add(m.id());
                }
            }
            return new Result(accepted, rejected);
        }

        /** The seller in use: follows merges (at most 10 steps). */
        private UUID survivorOf(UUID sellerId) {
            UUID current = sellerId;
            for (int i = 0; i < 10; i++) {
                Optional<Seller> s = sellers.byId(current);
                if (s.isEmpty() || !s.get().isMerged()) {
                    return current;
                }
                current = s.get().mergedInto();
            }
            return current;
        }

        private void stored(List<UUID> accepted, ChangeLog.Entity entity, UUID id, UUID branchId, UUID origin) {
            accepted.add(id);
            if (feed != null) {
                feed.record(entity, id, branchId, origin);
            }
        }

        private static void requireOwnBranch(Station station, UUID branchId) {
            if (!station.branchId().equals(branchId)) {
                throw new BusinessRuleException("La caja " + station.prefix() + " solo puede subir datos de su sede");
            }
        }
    }
}
