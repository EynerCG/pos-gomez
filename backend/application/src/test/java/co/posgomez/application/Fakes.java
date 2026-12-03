package co.posgomez.application;

import co.posgomez.application.gold.GoldPorts;
import co.posgomez.application.security.SecurityPorts;
import co.posgomez.domain.gold.BuyRate;
import co.posgomez.domain.gold.Karat;
import co.posgomez.domain.gold.ReferenceQuote;
import co.posgomez.domain.gold.Settings;
import co.posgomez.domain.security.AuditEntry;
import co.posgomez.domain.security.Branch;
import co.posgomez.domain.security.Station;
import co.posgomez.domain.security.User;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** In-memory adapters for security and gold: services are tested without a database or Spring. */
public final class Fakes {

    private Fakes() {
    }

    /** Clock that only moves when the test says so. */
    public static final class TestClock extends Clock {
        private Instant now = Instant.parse("2026-12-01T15:00:00Z");

        public void advance(Duration d) {
            now = now.plus(d);
        }

        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        public Clock withZone(ZoneId zone) {
            return this;
        }

        public Instant instant() {
            return now;
        }
    }

    /** "Hashes" by adding a prefix: enough to test the logic without Argon2's cost. */
    public static final class Hasher implements SecurityPorts.PasswordHasher {
        public String hash(String p) {
            return "hash:" + p;
        }

        public boolean matches(String p, String hash) {
            return ("hash:" + p).equals(hash);
        }
    }

    public static final class Issuer implements SecurityPorts.TokenIssuer {
        public SecurityPorts.AccessToken issue(User u) {
            return new SecurityPorts.AccessToken("token-" + u.username(), Instant.parse("2026-12-01T15:15:00Z"));
        }
    }

    public static final class Branches implements SecurityPorts.BranchRepository {
        final Map<UUID, Branch> data = new LinkedHashMap<>();

        public void save(Branch b) { data.put(b.id(), b); }

        public Optional<Branch> byId(UUID id) { return Optional.ofNullable(data.get(id)); }

        public List<Branch> all() { return new ArrayList<>(data.values()); }
    }

    public static final class Users implements SecurityPorts.UserRepository {
        final Map<UUID, User> data = new LinkedHashMap<>();

        public void save(User u) { data.put(u.id(), u); }

        public Optional<User> byId(UUID id) { return Optional.ofNullable(data.get(id)); }

        public Optional<User> byUsername(String username) {
            return data.values().stream().filter(u -> u.username().equals(username)).findFirst();
        }

        public List<User> all() { return new ArrayList<>(data.values()); }

        public boolean any() { return !data.isEmpty(); }
    }

    public static final class Sessions implements SecurityPorts.SessionRepository {
        public final Map<UUID, SecurityPorts.Session> data = new LinkedHashMap<>();

        public void save(SecurityPorts.Session s) { data.put(s.id(), s); }

        public Optional<SecurityPorts.Session> byHash(String hash) {
            return data.values().stream().filter(s -> s.tokenHash().equals(hash)).findFirst();
        }

        public void revokeAll(UUID userId) {
            data.replaceAll((id, s) -> s.userId().equals(userId)
                    ? new SecurityPorts.Session(s.id(), s.userId(), s.tokenHash(), s.createdAt(), s.expiresAt(), true,
                            s.replacedBy())
                    : s);
        }
    }

    public static final class Stations implements SecurityPorts.StationRepository {
        final Map<UUID, Station> data = new LinkedHashMap<>();

        public void save(Station s) { data.put(s.id(), s); }

        public Optional<Station> byId(UUID id) { return Optional.ofNullable(data.get(id)); }

        public List<Station> all() { return new ArrayList<>(data.values()); }

        public boolean prefixExists(String p) { return data.values().stream().anyMatch(s -> s.prefix().equals(p)); }
    }

    public static final class Audit implements SecurityPorts.AuditRepository {
        public final List<AuditEntry> data = new ArrayList<>();

        public void record(AuditEntry e) { data.add(e); }

        public List<AuditEntry> latest(co.posgomez.application.Page page) {
            return data.reversed().stream().skip(page.offset()).limit(page.size()).toList();
        }
    }

    public static final class Karats implements GoldPorts.KaratRepository {
        final Map<UUID, Karat> data = new LinkedHashMap<>();

        public void save(Karat k) { data.put(k.id(), k); }

        public Optional<Karat> byId(UUID id) { return Optional.ofNullable(data.get(id)); }

        public Optional<Karat> byCode(String c) {
            return data.values().stream().filter(k -> k.code().equals(c)).findFirst();
        }

        public List<Karat> all() {
            return data.values().stream().sorted(Comparator.comparingInt(Karat::sortOrder)).toList();
        }
    }

    public static final class Quotes implements GoldPorts.QuoteRepository {
        final List<ReferenceQuote> data = new ArrayList<>();

        public void save(ReferenceQuote q) { data.add(q); }

        public Optional<ReferenceQuote> byId(UUID id) {
            return data.stream().filter(q -> q.id().equals(id)).findFirst();
        }

        public Optional<ReferenceQuote> latest() {
            return data.isEmpty() ? Optional.empty() : Optional.of(data.getLast());
        }

        public List<ReferenceQuote> between(Instant from, Instant to) {
            return data.stream().filter(q -> !q.quotedAt().isBefore(from) && q.quotedAt().isBefore(to))
                    .sorted(Comparator.comparing(ReferenceQuote::quotedAt)).toList();
        }
    }

    public static final class BuyRates implements GoldPorts.BuyRateRepository {
        final List<BuyRate> data = new ArrayList<>();

        public void save(BuyRate r) { data.add(r); }

        public Optional<BuyRate> current(UUID karatId) {
            return history(karatId, co.posgomez.application.Page.first(1)).stream().findFirst();
        }

        public List<BuyRate> history(UUID karatId, co.posgomez.application.Page page) {
            return data.reversed().stream().filter(r -> r.karatId().equals(karatId)).skip(page.offset())
                    .limit(page.size()).toList();
        }

        public boolean exists(UUID id) { return data.stream().anyMatch(r -> r.id().equals(id)); }
    }

    public static final class SettingsStore implements GoldPorts.SettingsRepository {
        Settings value;

        public Optional<Settings> get() { return Optional.ofNullable(value); }

        public void save(Settings s) { value = s; }
    }
}
