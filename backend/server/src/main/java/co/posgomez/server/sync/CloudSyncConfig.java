package co.posgomez.server.sync;

import co.posgomez.application.ChangeLog;
import co.posgomez.application.purchase.PurchasePorts;
import co.posgomez.application.smelting.SmeltingService;
import co.posgomez.application.sync.ChangeFeed;
import co.posgomez.application.sync.StationUpload;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.PageRequest;

import java.time.Clock;
import java.util.UUID;

/** Cloud side of the sync: the change feed, storing station uploads and building station downloads. */
@Configuration
class CloudSyncConfig {

    @Bean
    ChangeFeed changeFeed(ChangeFeedJpa jpa, Clock clock) {
        return new ChangeFeed() {
            public void record(ChangeLog.Entity entity, UUID id, UUID branchId, UUID origin) {
                ChangeFeedEntity e = new ChangeFeedEntity();
                e.entity = entity.name();
                e.entityId = id.toString();
                e.branchId = branchId == null ? null : branchId.toString();
                e.originStationId = origin == null ? null : origin.toString();
                e.recordedAtMs = clock.millis();
                jpa.save(e);
            }

            public java.util.List<Entry> after(UUID branchId, long cursor, UUID excludeOrigin, int limit) {
                return jpa.after(branchId.toString(), cursor, excludeOrigin.toString(), PageRequest.of(0, limit)).stream()
                        .map(e -> new Entry(e.seq, ChangeLog.Entity.valueOf(e.entity), UUID.fromString(e.entityId)))
                        .toList();
            }
        };
    }

    /** What the cloud does itself (web purchases, lots…) also goes to the feed, so the stations download it. */
    @Bean
    ChangeLog changeLog(ChangeFeed feed) {
        return (entity, id, branchId) -> feed.record(entity, id, branchId, null);
    }

    @Bean
    StationUpload.Apply applyStationUpload(PurchasePorts.ShiftRepository shifts, PurchasePorts.SellerRepository sellers,
                                           PurchasePorts.PurchaseRepository purchases,
                                           PurchasePorts.CashMovementRepository cash, PurchasePorts.LedgerRepository ledger,
                                           SmeltingService.SmeltingRepository lots, ChangeFeed feed) {
        return new StationUpload.Apply(shifts, sellers, purchases, cash, ledger, lots, feed);
    }

    @Bean
    ChangeFeed.Reader changeFeedReader(ChangeFeed feed, PurchasePorts.ShiftRepository shifts,
                                       PurchasePorts.SellerRepository sellers, PurchasePorts.PurchaseRepository purchases,
                                       PurchasePorts.CashMovementRepository cash, PurchasePorts.LedgerRepository ledger,
                                       SmeltingService.SmeltingRepository lots) {
        return new ChangeFeed.Reader(feed, shifts, sellers, purchases, cash, ledger, lots);
    }
}
