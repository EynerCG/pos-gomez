package co.posgomez.api.monitoring;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Unexpected errors (HTTP 500) of this process, in memory: how many in the last 24 hours and the last one, for the
 * monitoring screen. The full detail goes to the log with the same request id.
 */
public class ErrorLog {

    static final Duration WINDOW = Duration.ofHours(24);
    /** Enough to count a bad day without growing forever. */
    static final int MAX_TRACKED = 10_000;

    private final Deque<Instant> recent = new ArrayDeque<>();
    private final Clock clock;
    private LastError last;

    public ErrorLog(Clock clock) {
        this.clock = clock;
    }

    /** @param requestId the same id written to the log and returned to the user */
    public record LastError(Instant at, String requestId, String type, String path) {
    }

    public synchronized void record(String requestId, Throwable error, String path) {
        Instant now = clock.instant();
        recent.addLast(now);
        if (recent.size() > MAX_TRACKED) {
            recent.removeFirst();
        }
        last = new LastError(now, requestId, error.getClass().getSimpleName(), path);
    }

    public synchronized int lastDay() {
        Instant from = clock.instant().minus(WINDOW);
        while (!recent.isEmpty() && recent.peekFirst().isBefore(from)) {
            recent.removeFirst();
        }
        return recent.size();
    }

    public synchronized LastError last() {
        return last;
    }
}
