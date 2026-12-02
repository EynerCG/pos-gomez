package co.posgomez.local.sync;

import org.springframework.stereotype.Component;

import java.time.Instant;

/** In-memory status of the last sync, to show it on the station. */
@Component
class SyncStatus {

    private volatile Instant lastSuccess;
    private volatile String lastError;

    void success() {
        lastSuccess = Instant.now();
        lastError = null;
    }

    void failure(String message) {
        lastError = message;
    }

    Instant lastSuccess() {
        return lastSuccess;
    }

    String lastError() {
        return lastError;
    }
}
