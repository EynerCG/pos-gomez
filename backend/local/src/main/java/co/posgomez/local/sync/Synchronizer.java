package co.posgomez.local.sync;

import co.posgomez.application.sync.ApplyOrganization;
import co.posgomez.application.sync.StationOrganization;
import co.posgomez.application.sync.ChangeFeed;
import co.posgomez.application.sync.StationRates;
import co.posgomez.application.sync.StationUpload;
import co.posgomez.local.station.OutboxUploader;
import co.posgomez.local.station.StationConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;


/**
 * Sync cycle of the station (ADR-003): downloads its organization (branch and users), uploads the outbox,
 * downloads the gold rates and then what changed in its branch (done by the cloud or other stations) after its
 * cursor.
 */
@Component
public class Synchronizer {

    private static final Logger log = LoggerFactory.getLogger(Synchronizer.class);
    private static final int MAX_PAGES = 20;

    private final ApplyOrganization applyOrganization;
    private final StationRates.Apply applyRates;
    private final StationConfig.IdentityStore identity;
    private final OutboxUploader outbox;
    private final StationUpload.Apply applyChanges;
    private final CloudClient cloud;
    private final SyncStatus status;

    Synchronizer(ApplyOrganization applyOrganization, StationRates.Apply applyRates, StationConfig.IdentityStore identity,
                 OutboxUploader outbox, StationUpload.Apply applyChanges, CloudClient cloud, SyncStatus status) {
        this.applyChanges = applyChanges;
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

    public long rejected() {
        return outbox.rejected();
    }

    /** Pages of at most 500 changes until the cloud has nothing new (at most 20 pages per cycle). */
    private void downloadChanges() {
        for (int page = 0; page < MAX_PAGES; page++) {
            long cursor = identity.cursor();
            ChangeFeed.Download download = cloud.get("/api/sync/changes?after=" + cursor, ChangeFeed.Download.class);
            if (download == null || download.cursor() <= cursor) {
                return;
            }
            applyChanges.store(download.facts(), null);
            identity.saveCursor(download.cursor());
        }
    }

    @Transactional
    public void sync() {
        try {
            // First: if the station was revoked, the cloud answers 401 here and nothing else is synced.
            StationOrganization organization = cloud.get("/api/sync/organization", StationOrganization.class);
            applyOrganization.apply(organization);
            identity.save(organization);
            outbox.upload(upload -> cloud.post("/api/sync/upload", upload,
                    new ParameterizedTypeReference<StationUpload.Result>() { }));
            applyRates.apply(cloud.get("/api/sync/rates", StationRates.class));
            downloadChanges();
            status.success();
        } catch (RuntimeException e) {
            // No internet or the cloud is asleep: the station keeps working and retries on the next cycle.
            status.failure(e.getMessage());
            log.info("Sync pending: {}", e.getMessage());
        }
    }
}
