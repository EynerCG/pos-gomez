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
        return new Status(true, synchronizer.pending(), status.lastSuccess(), status.lastError());
    }

    @PostMapping("/now")
    Status syncNow() {
        synchronizer.sync();
        return status();
    }

    record Status(boolean localMode, long pendingChanges, Instant lastSync, String lastError) {
    }
}
