package co.posgomez.application.security;

import co.posgomez.domain.common.Ids;
import co.posgomez.domain.security.User;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Login, refresh and logout.
 * <ul>
 *   <li>Short access token (JWT, minutes) for each request.</li>
 *   <li>Long refresh token (days), single use: refreshing returns a new one. If someone reuses an already
 *       refreshed token, every session of the user is closed.</li>
 *   <li>Five failed attempts lock the account for 15 minutes.</li>
 * </ul>
 */
public class SessionService {

    static final Duration REFRESH_DURATION = Duration.ofDays(30);
    static final String FAILURE_MESSAGE = "Usuario o contraseña incorrectos, o cuenta bloqueada por unos minutos";

    private final SecurityPorts.UserRepository users;
    private final SecurityPorts.SessionRepository sessions;
    private final SecurityPorts.PasswordHasher hasher;
    private final SecurityPorts.TokenIssuer issuer;
    private final Clock clock;
    /** Filler hash: when the user does not exist it is checked anyway, so response time does not reveal it. */
    private final String fillerHash;

    public SessionService(SecurityPorts.UserRepository users, SecurityPorts.SessionRepository sessions,
                          SecurityPorts.PasswordHasher hasher, SecurityPorts.TokenIssuer issuer, Clock clock) {
        this.users = users;
        this.sessions = sessions;
        this.hasher = hasher;
        this.issuer = issuer;
        this.clock = clock;
        this.fillerHash = hasher.hash(Secrets.generate());
    }

    public record Login(User user, SecurityPorts.AccessToken access, String refreshToken, Instant refreshExpiresAt) {
    }

    public Login login(String username, String password) {
        Instant now = clock.instant();
        Optional<User> found = users.byUsername(User.normalize(username));
        if (found.isEmpty()) {
            hasher.matches(password == null ? "" : password, fillerHash);
            throw new AuthenticationFailedException(FAILURE_MESSAGE);
        }
        User user = found.get();
        if (!user.active() || user.isLocked(now)) {
            throw new AuthenticationFailedException(FAILURE_MESSAGE);
        }
        if (password == null || !hasher.matches(password, user.passwordHash())) {
            users.save(user.withFailedAttempt(now));
            throw new AuthenticationFailedException(FAILURE_MESSAGE);
        }
        User updated = user.failedAttempts() == 0 && user.lockedUntil() == null ? user : user.withSuccessfulLogin(now);
        if (updated != user) {
            users.save(updated);
        }
        return openSession(updated, now);
    }

    public Login refresh(String refreshToken) {
        Instant now = clock.instant();
        SecurityPorts.Session session = sessions.byHash(Secrets.hash(refreshToken == null ? "" : refreshToken))
                .orElseThrow(() -> new AuthenticationFailedException("Sesión no válida"));
        if (session.replacedBy() != null) {
            // An already used token showed up again: someone copied it. Close everything.
            sessions.revokeAll(session.userId());
            throw new AuthenticationFailedException("Sesión no válida");
        }
        if (session.revoked() || !now.isBefore(session.expiresAt())) {
            throw new AuthenticationFailedException("Sesión vencida");
        }
        User user = users.byId(session.userId())
                .filter(User::active)
                .orElseThrow(() -> new AuthenticationFailedException("Sesión no válida"));
        Login next = openSession(user, now);
        SecurityPorts.Session nextSession = sessions.byHash(Secrets.hash(next.refreshToken())).orElseThrow();
        sessions.save(new SecurityPorts.Session(session.id(), session.userId(), session.tokenHash(), session.createdAt(),
                session.expiresAt(), true, nextSession.id()));
        return next;
    }

    public void logout(String refreshToken) {
        sessions.byHash(Secrets.hash(refreshToken == null ? "" : refreshToken))
                .ifPresent(s -> sessions.save(new SecurityPorts.Session(s.id(), s.userId(), s.tokenHash(), s.createdAt(),
                        s.expiresAt(), true, s.replacedBy())));
    }

    private Login openSession(User user, Instant now) {
        String token = Secrets.generate();
        Instant expiresAt = now.plus(REFRESH_DURATION);
        sessions.save(new SecurityPorts.Session(Ids.next(), user.id(), Secrets.hash(token), now, expiresAt, false, null));
        return new Login(user, issuer.issue(user), token, expiresAt);
    }
}
