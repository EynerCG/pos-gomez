package co.posgomez.application.sync;

import co.posgomez.application.ChangeLog;
import co.posgomez.application.purchase.PurchasePorts;
import co.posgomez.application.smelting.SmeltingService;
import co.posgomez.domain.security.Station;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

/**
 * Change feed of the cloud: every fact stored in the cloud gets an increasing sequence number. A station downloads
 * the changes of its branch after the last number it saw (its cursor), so it only receives what is new.
 */
public interface ChangeFeed {

    /**
     * @param branchId null for company-wide data (sellers), which every station receives
     * @param origin   station that did the change, which does not need it back; null when done in the cloud
     */
    void record(ChangeLog.Entity entity, UUID id, UUID branchId, UUID origin);

    /** Changes of a branch (and company-wide ones) after a cursor, excluding those done by a station. */
    List<Entry> after(UUID branchId, long cursor, UUID excludeOrigin, int limit);

    record Entry(long sequence, ChangeLog.Entity entity, UUID id) {
    }

    /** What a station downloads: the facts and the cursor to ask from next time. */
    record Download(long cursor, StationUpload facts) {
    }

    /** In the cloud: builds the download of a station from the feed and the repositories. */
    class Reader {

        private final ChangeFeed feed;
        private final PurchasePorts.ShiftRepository shifts;
        private final PurchasePorts.SellerRepository sellers;
        private final PurchasePorts.PurchaseRepository purchases;
        private final PurchasePorts.CashMovementRepository cash;
        private final PurchasePorts.LedgerRepository ledger;
        private final SmeltingService.SmeltingRepository lots;

        public Reader(ChangeFeed feed, PurchasePorts.ShiftRepository shifts, PurchasePorts.SellerRepository sellers,
                      PurchasePorts.PurchaseRepository purchases, PurchasePorts.CashMovementRepository cash,
                      PurchasePorts.LedgerRepository ledger, SmeltingService.SmeltingRepository lots) {
            this.feed = feed;
            this.shifts = shifts;
            this.sellers = sellers;
            this.purchases = purchases;
            this.cash = cash;
            this.ledger = ledger;
            this.lots = lots;
        }

        public Download changesFor(Station station, long cursor, int limit) {
            List<Entry> entries = feed.after(station.branchId(), cursor, station.id(), Math.clamp(limit, 1, 1000));
            long next = entries.stream().mapToLong(Entry::sequence).max().orElse(cursor);
            return new Download(next, new StationUpload(
                    load(entries, ChangeLog.Entity.SHIFT, shifts::byId),
                    load(entries, ChangeLog.Entity.SELLER, sellers::byId),
                    load(entries, ChangeLog.Entity.PURCHASE, purchases::byId),
                    load(entries, ChangeLog.Entity.CASH_MOVEMENT, cash::byId),
                    load(entries, ChangeLog.Entity.LEDGER_MOVEMENT, ledger::byId),
                    load(entries, ChangeLog.Entity.SMELTING_LOT, lots::byId)));
        }

        private static <T> List<T> load(List<Entry> entries, ChangeLog.Entity type, Function<UUID, Optional<T>> finder) {
            return entries.stream().filter(e -> e.entity() == type).map(Entry::id).distinct()
                    .map(finder).flatMap(Optional::stream).toList();
        }
    }
}
