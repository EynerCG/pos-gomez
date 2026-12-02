package co.posgomez.local.station;

import co.posgomez.application.ChangeLog;
import co.posgomez.application.OperatingPoint;
import co.posgomez.application.purchase.PurchasePorts;
import co.posgomez.application.smelting.SmeltingService;
import co.posgomez.application.sync.StationOrganization;
import co.posgomez.application.sync.StationUpload;
import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.common.Ids;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.util.UUID;

/**
 * How the station operates: always in its own branch, with its own receipt prefix, and every change goes to the
 * outbox in the same transaction so it is uploaded later (ADR-003).
 */
@Configuration
public class StationConfig {

    /** Until the first sync the station does not know its branch or prefix and cannot operate. */
    @Bean
    OperatingPoint operatingPoint(StationIdentityJpa identity) {
        return (who, requestedBranch) -> {
            StationIdentityEntity e = identity.findById(StationIdentityEntity.ID)
                    .orElseThrow(() -> new BusinessRuleException(
                            "La caja aún no ha sincronizado con la nube: conéctala a internet una vez"));
            UUID branchId = UUID.fromString(e.branchId);
            who.requireBranch(branchId);
            return new OperatingPoint.Location(branchId, UUID.fromString(e.stationId), e.prefix);
        };
    }

    @Bean
    ChangeLog changeLog(OutboxJpa outbox, Clock clock) {
        return (entity, id, branchId) -> {
            OutboxEntity e = new OutboxEntity();
            e.id = Ids.next().toString();
            e.entity = entity.name();
            e.entityId = id.toString();
            e.createdAtMs = clock.millis();
            outbox.save(e);
        };
    }

    /** Stores the station identity received from the cloud (station id, branch and receipt prefix). */
    @Bean
    IdentityStore identityStore(StationIdentityJpa identity) {
        return new IdentityStore() {
            public void save(StationOrganization organization) {
                StationIdentityEntity e = identity.findById(StationIdentityEntity.ID).orElseGet(StationIdentityEntity::new);
                e.id = StationIdentityEntity.ID;
                e.stationId = organization.stationId().toString();
                e.branchId = organization.branch().id().toString();
                e.prefix = organization.prefix();
                identity.save(e);
            }

            public long cursor() {
                return identity.findById(StationIdentityEntity.ID).map(e -> e.changeCursor).orElse(0L);
            }

            public void saveCursor(long cursor) {
                identity.findById(StationIdentityEntity.ID).ifPresent(e -> {
                    e.changeCursor = cursor;
                    identity.save(e);
                });
            }
        };
    }

    /** On the station: stores what other stations of the branch did. Not written to the outbox: it is not ours. */
    @Bean
    StationUpload.Apply applyDownloadedChanges(PurchasePorts.ShiftRepository shifts, PurchasePorts.SellerRepository sellers,
                                               PurchasePorts.PurchaseRepository purchases,
                                               PurchasePorts.CashMovementRepository cash,
                                               PurchasePorts.LedgerRepository ledger,
                                               SmeltingService.SmeltingRepository lots) {
        return new StationUpload.Apply(shifts, sellers, purchases, cash, ledger, lots, null);
    }

    public interface IdentityStore {
        void save(StationOrganization organization);

        /** Last change of the cloud feed already applied; 0 before the first download. */
        long cursor();

        void saveCursor(long cursor);
    }
}
