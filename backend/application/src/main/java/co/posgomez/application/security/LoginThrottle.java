package co.posgomez.application.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Limits failed logins per IP address, on top of the per-user lockout: someone trying many usernames from the
 * same place is stopped even though no single account reaches its limit. In memory (one instance in Render and
 * one per station is enough); a restart clears it.
 * <ul>
 *   <li>{@link #MAX_FAILURES} failed attempts within {@link #WINDOW} block the address for {@link #BLOCK}.</li>
 *   <li>A successful login does not clear the count, so a valid account cannot be used to reset it.</li>
 * </ul>
 */
public class LoginThrottle {

    public static final int MAX_FAILURES = 20;
    public static final Duration WINDOW = Duration.ofMinutes(15);
    public static final Duration BLOCK = Duration.ofMinutes(15);
    /** Above this many tracked addresses, expired ones are removed. */
    static final int CLEANUP_THRESHOLD = 10_000;

    private final Map<String, Attempts> byAddress = new ConcurrentHashMap<>();
    private final Clock clock;

    public LoginThrottle(Clock clock) {
        this.clock = clock;
    }

    /** Thrown before checking the password when the address is blocked. */
    public static final class TooManyAttemptsException extends RuntimeException {
        private final Duration retryAfter;

        public TooManyAttemptsException(Duration retryAfter) {
            super("Demasiados intentos fallidos desde este equipo. Intenta de nuevo en "
                    + Math.max(1, retryAfter.toMinutes()) + " minutos");
            this.retryAfter = retryAfter;
        }

        public Duration retryAfter() {
            return retryAfter;
        }
    }

    private record Attempts(int failures, Instant windowStart, Instant blockedUntil) {
    }

    public void check(String address) {
        Instant now = clock.instant();
        Attempts a = byAddress.get(key(address));
        if (a != null && a.blockedUntil() != null && now.isBefore(a.blockedUntil())) {
            throw new TooManyAttemptsException(Duration.between(now, a.blockedUntil()));
        }
    }

    public void failed(String address) {
        Instant now = clock.instant();
        byAddress.compute(key(address), (k, a) -> {
            if (a == null || !now.isBefore(a.windowStart().plus(WINDOW))
                    || (a.blockedUntil() != null && !now.isBefore(a.blockedUntil()))) {
                return new Attempts(1, now, null);
            }
            int failures = a.failures() + 1;
            return new Attempts(failures, a.windowStart(), failures >= MAX_FAILURES ? now.plus(BLOCK) : null);
        });
        if (byAddress.size() > CLEANUP_THRESHOLD) {
            byAddress.values().removeIf(a -> !now.isBefore(a.windowStart().plus(WINDOW).plus(BLOCK)));
        }
    }

    private static String key(String address) {
        return address == null || address.isBlank() ? "?" : address;
    }
}
