package co.posgomez.domain.security;

import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.common.Ids;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Person who signs in.
 *
 * @param username       login name, lower case and unique
 * @param passwordHash   Argon2 hash (never the password)
 * @param branchId       required for an admin; null for the owner
 * @param failedAttempts consecutive failed logins since the last success
 * @param lockedUntil    null when not locked
 */
public record User(UUID id, String username, String name, String passwordHash, Role role, UUID branchId,
                   boolean active, int failedAttempts, Instant lockedUntil, Instant updatedAt) {

    public static final int MAX_ATTEMPTS = 5;
    public static final Duration LOCKOUT = Duration.ofMinutes(15);

    public User {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(role, "role");
        Objects.requireNonNull(passwordHash, "passwordHash");
        Objects.requireNonNull(updatedAt, "updatedAt");
        username = normalize(username);
        if (!username.matches("[a-z0-9._-]{3,40}")) {
            throw new BusinessRuleException("El usuario debe tener de 3 a 40 letras, números, punto, guion o guion bajo");
        }
        if (name == null || name.isBlank()) {
            throw new BusinessRuleException("El usuario necesita un nombre");
        }
        name = name.strip();
        if (role == Role.ADMIN && branchId == null) {
            throw new BusinessRuleException("Un administrador debe tener una sede");
        }
        if (role == Role.OWNER && branchId != null) {
            throw new BusinessRuleException("El dueño ve todas las sedes: no se le asigna una");
        }
        if (failedAttempts < 0) {
            throw new IllegalArgumentException("failedAttempts");
        }
    }

    public static String normalize(String username) {
        return username == null ? "" : username.strip().toLowerCase(Locale.ROOT);
    }

    public static User create(String username, String name, String passwordHash, Role role, UUID branchId,
                              Instant now) {
        return new User(Ids.next(), username, name, passwordHash, role, branchId, true, 0, null, now);
    }

    public boolean isLocked(Instant now) {
        return lockedUntil != null && now.isBefore(lockedUntil);
    }

    /** Counts a failed attempt; on reaching the maximum it locks for {@link #LOCKOUT} and resets the count. */
    public User withFailedAttempt(Instant now) {
        int attempts = failedAttempts + 1;
        boolean lock = attempts >= MAX_ATTEMPTS;
        return new User(id, username, name, passwordHash, role, branchId, active, lock ? 0 : attempts,
                lock ? now.plus(LOCKOUT) : lockedUntil, now);
    }

    public User withSuccessfulLogin(Instant now) {
        return new User(id, username, name, passwordHash, role, branchId, active, 0, null, now);
    }

    public User withActive(boolean newActive, Instant now) {
        return new User(id, username, name, passwordHash, role, branchId, newActive, 0, null, now);
    }

    public User withPassword(String newHash, Instant now) {
        return new User(id, username, name, newHash, role, branchId, active, 0, null, now);
    }
}
