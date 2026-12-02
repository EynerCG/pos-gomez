package co.posgomez.local.sync;

import co.posgomez.application.sync.ApplyOrganization;
import co.posgomez.application.sync.StationOrganization;
import co.posgomez.application.sync.StationRates;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sync cycle of the station: downloads its organization (branch and users) and the gold rates.
 * Uploading purchases and repurchase agreements (outbox) comes with milestone 4 (ADR-003).
 */
@Component
public class Synchronizer {

    private static final Logger log = LoggerFactory.getLogger(Synchronizer.class);

    private final ApplyOrganization applyOrganization;
    private final StationRates.Apply applyRates;
    private final CloudClient cloud;
    private final SyncStatus status;

    Synchronizer(ApplyOrganization applyOrganization, StationRates.Apply applyRates, CloudClient cloud,
                 SyncStatus status) {
        this.applyOrganization = applyOrganization;
        this.applyRates = applyRates;
        this.cloud = cloud;
        this.status = status;
    }

    @Transactional
    public void sync() {
        try {
            // First: if the station was revoked, the cloud answers 401 here and nothing else is synced.
            applyOrganization.apply(cloud.get("/api/sync/organization", StationOrganization.class));
            applyRates.apply(cloud.get("/api/sync/rates", StationRates.class));
            status.success();
        } catch (RuntimeException e) {
            // No internet or the cloud is asleep: the station keeps working and retries on the next cycle.
            status.failure(e.getMessage());
            log.info("Sync pending: {}", e.getMessage());
        }
    }
}
