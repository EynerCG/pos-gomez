package co.posgomez.application.security;

import co.posgomez.application.Page;
import co.posgomez.domain.security.AuditEntry;
import co.posgomez.domain.security.Branch;
import co.posgomez.domain.security.Station;
import co.posgomez.domain.security.User;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Output ports of the security module. Implemented by adapters (JPA, Argon2, JWT). */
public final class SecurityPorts {

    private SecurityPorts() {
    }

    public interface BranchRepository {
        void save(Branch branch);

        Optional<Branch> byId(UUID id);

        List<Branch> all();
    }

    public interface UserRepository {
        void save(User user);

        Optional<User> byId(UUID id);

        Optional<User> byUsername(String username);

        List<User> all();

        boolean any();
    }

    public interface StationRepository {
        void save(Station station);

        Optional<Station> byId(UUID id);

        List<Station> all();

        boolean prefixExists(String prefix);
    }

    /**
     * Session opened with a refresh token. Only the token hash is stored.
     *
     * @param replacedBy session that replaced it on refresh; if an already refreshed token shows up again,
     *                   someone copied it and every session of the user is closed
     */
    public record Session(UUID id, UUID userId, String tokenHash, Instant createdAt, Instant expiresAt, boolean revoked,
                          UUID replacedBy) {
    }

    public interface SessionRepository {
        void save(Session session);

        Optional<Session> byHash(String tokenHash);

        void revokeAll(UUID userId);
    }

    public interface AuditRepository {
        void record(AuditEntry entry);

        /** Most recent first. */
        List<AuditEntry> latest(Page page);
    }

    /** Password hashing (Argon2 in the adapter). */
    public interface PasswordHasher {
        String hash(String password);

        boolean matches(String password, String hash);
    }

    /** Issues the short access token (JWT in the adapter). */
    public interface TokenIssuer {
        AccessToken issue(User user);
    }

    public record AccessToken(String value, Instant expiresAt) {
    }
}
