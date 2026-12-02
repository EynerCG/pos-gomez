package co.posgomez.local.sync;

import co.posgomez.application.sync.ApplyOrganization;
import co.posgomez.application.sync.StationOrganization;
import co.posgomez.application.sync.StationRates;
import co.posgomez.local.station.OutboxUploader;
import co.posgomez.local.station.StationConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Sync cycle of the station: downloads its organization (branch and users), uploads the outbox (shifts,
 * sellers, purchases, cash and ledger movements) and downloads the gold rates (ADR-003).
 */
@Component
public class Synchronizer {

    private static final Logger log = LoggerFactory.getLogger(Synchronizer.class);

    private final ApplyOrganization applyOrganization;
    private final StationRates.Apply applyRates;
    private final StationConfig.IdentityStore identity;
    private final OutboxUploader outbox;
    private final CloudClient cloud;
    private final SyncStatus status;

    Synchronizer(ApplyOrganization applyOrganization, StationRates.Apply applyRates, StationConfig.IdentityStore identity,
                 OutboxUploader outbox, CloudClient cloud, SyncStatus status) {
        this.identity = identity;
        this.outbox = outbox;
        this.applyOrganization = applyOrganization;
        this.applyRates = applyRates;
        this.cloud = cloud;
        this.status = status;
    }

    public long pending() {
        return outbox.pending();
    }

    @Transactional
    public void sync() {
        try {
            // First: if the station was revoked, the cloud answers 401 here and nothing else is synced.
            StationOrganization organization = cloud.get("/api/sync/organization", StationOrganization.class);
            applyOrganization.apply(organization);
            identity.save(organization);
            outbox.upload(upload -> cloud.post("/api/sync/upload", upload, new ParameterizedTypeReference<List<UUID>>() { }));
            applyRates.apply(cloud.get("/api/sync/rates", StationRates.class));
            status.success();
        } catch (RuntimeException e) {
            // No internet or the cloud is asleep: the station keeps working and retries on the next cycle.
            status.failure(e.getMessage());
            log.info("Sync pending: {}", e.getMessage());
        }
    }
}
