package co.posgomez.local.sync;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

/** Only on the station: the screen shows pending changes, when it last synced and the last error. */
@RestController
@RequestMapping("/api/sync")
class SyncStatusController {

    private final Synchronizer synchronizer;
    private final SyncStatus status;

    SyncStatusController(Synchronizer synchronizer, SyncStatus status) {
        this.synchronizer = synchronizer;
        this.status = status;
    }

    @GetMapping("/status")
    Status status() {
        return new Status(true, synchronizer.pending(), synchronizer.rejected(), status.lastSuccess(), status.lastError());
    }

    @PostMapping("/now")
    Status syncNow() {
        synchronizer.sync();
        return status();
    }

    /** @param rejectedChanges changes the cloud rejected because of a conflict: someone must review them */
    record Status(boolean localMode, long pendingChanges, long rejectedChanges, Instant lastSync, String lastError) {
    }
}
