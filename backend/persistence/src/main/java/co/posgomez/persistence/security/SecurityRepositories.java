package co.posgomez.persistence.security;

import co.posgomez.application.Page;
import co.posgomez.application.security.SecurityPorts;
import co.posgomez.domain.security.AuditEntry;
import co.posgomez.domain.security.Branch;
import co.posgomez.domain.security.Role;
import co.posgomez.domain.security.Station;
import co.posgomez.domain.security.User;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.PageRequest;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static co.posgomez.persistence.Columns.instant;
import static co.posgomez.persistence.Columns.millis;
import static co.posgomez.persistence.Columns.text;
import static co.posgomez.persistence.Columns.uuid;

/** JPA adapters for the security ports. The same in the cloud (PostgreSQL) and on the station (SQLite). */
@Configuration
public class SecurityRepositories {

    @Bean
    SecurityPorts.BranchRepository branchRepository(BranchJpa jpa) {
        return new SecurityPorts.BranchRepository() {
            public void save(Branch b) {
                BranchEntity e = jpa.findById(b.id().toString()).orElseGet(BranchEntity::new);
                e.id = b.id().toString();
                e.name = b.name();
                e.address = b.address();
                e.active = b.active();
                jpa.save(e);
            }

            public Optional<Branch> byId(UUID id) {
                return jpa.findById(id.toString()).map(SecurityRepositories::branch);
            }

            public List<Branch> all() {
                return jpa.findAll().stream().map(SecurityRepositories::branch).toList();
            }
        };
    }

    @Bean
    SecurityPorts.UserRepository userRepository(UserJpa jpa) {
        return new SecurityPorts.UserRepository() {
            public void save(User u) {
                UserEntity e = jpa.findById(u.id().toString()).orElseGet(UserEntity::new);
                e.id = u.id().toString();
                e.username = u.username();
                e.name = u.name();
                e.passwordHash = u.passwordHash();
                e.role = u.role().name();
                e.branchId = text(u.branchId());
                e.active = u.active();
                e.failedAttempts = u.failedAttempts();
                e.lockedUntilMs = millis(u.lockedUntil());
                e.updatedAtMs = u.updatedAt().toEpochMilli();
                jpa.save(e);
            }

            public Optional<User> byId(UUID id) {
                return jpa.findById(id.toString()).map(SecurityRepositories::user);
            }

            public Optional<User> byUsername(String username) {
                return jpa.findByUsername(username).map(SecurityRepositories::user);
            }

            public List<User> all() {
                return jpa.findAll().stream().map(SecurityRepositories::user).toList();
            }

            public boolean any() {
                return jpa.count() > 0;
            }
        };
    }

    @Bean
    SecurityPorts.SessionRepository sessionRepository(SessionJpa jpa) {
        return new SecurityPorts.SessionRepository() {
            public void save(SecurityPorts.Session s) {
                SessionEntity e = jpa.findById(s.id().toString()).orElseGet(SessionEntity::new);
                e.id = s.id().toString();
                e.userId = s.userId().toString();
                e.tokenHash = s.tokenHash();
                e.createdAtMs = s.createdAt().toEpochMilli();
                e.expiresAtMs = s.expiresAt().toEpochMilli();
                e.revoked = s.revoked();
                e.replacedBy = text(s.replacedBy());
                jpa.save(e);
            }

            public Optional<SecurityPorts.Session> byHash(String tokenHash) {
                return jpa.findByTokenHash(tokenHash).map(e -> new SecurityPorts.Session(uuid(e.id), uuid(e.userId),
                        e.tokenHash, instant(e.createdAtMs), instant(e.expiresAtMs), e.revoked, uuid(e.replacedBy)));
            }

            public void revokeAll(UUID userId) {
                jpa.revokeAll(userId.toString());
            }
        };
    }

    @Bean
    SecurityPorts.StationRepository stationRepository(StationJpa jpa) {
        return new SecurityPorts.StationRepository() {
            public void save(Station s) {
                StationEntity e = jpa.findById(s.id().toString()).orElseGet(StationEntity::new);
                e.id = s.id().toString();
                e.name = s.name();
                e.branchId = s.branchId().toString();
                e.prefix = s.prefix();
                e.secretHash = s.secretHash();
                e.revoked = s.revoked();
                e.registeredAtMs = s.registeredAt().toEpochMilli();
                e.lastSyncAtMs = millis(s.lastSyncAt());
                jpa.save(e);
            }

            public Optional<Station> byId(UUID id) {
                return jpa.findById(id.toString()).map(SecurityRepositories::station);
            }

            public List<Station> all() {
                return jpa.findAll().stream().map(SecurityRepositories::station).toList();
            }

            public boolean prefixExists(String prefix) {
                return jpa.existsByPrefix(prefix);
            }
        };
    }

    @Bean
    SecurityPorts.AuditRepository auditRepository(AuditEntryJpa jpa) {
        return new SecurityPorts.AuditRepository() {
            public void record(AuditEntry a) {
                AuditEntryEntity e = new AuditEntryEntity();
                e.id = a.id().toString();
                e.occurredAtMs = a.occurredAt().toEpochMilli();
                e.userId = text(a.userId());
                e.branchId = text(a.branchId());
                e.action = a.action();
                e.entity = a.entity();
                e.entityId = text(a.entityId());
                e.detail = a.detail().length() > 1000 ? a.detail().substring(0, 1000) : a.detail();
                jpa.save(e);
            }

            public List<AuditEntry> latest(Page page) {
                return jpa.findAllByOrderByOccurredAtMsDesc(PageRequest.of(page.number(), page.size())).stream()
                        .map(e -> new AuditEntry(uuid(e.id), instant(e.occurredAtMs), uuid(e.userId), uuid(e.branchId),
                                e.action, e.entity, uuid(e.entityId), e.detail))
                        .toList();
            }
        };
    }

    static Branch branch(BranchEntity e) {
        return new Branch(uuid(e.id), e.name, e.address, e.active);
    }

    static User user(UserEntity e) {
        return new User(uuid(e.id), e.username, e.name, e.passwordHash, Role.valueOf(e.role), uuid(e.branchId), e.active,
                e.failedAttempts, instant(e.lockedUntilMs), instant(e.updatedAtMs));
    }

    static Station station(StationEntity e) {
        return new Station(uuid(e.id), e.name, uuid(e.branchId), e.prefix, e.secretHash, e.revoked,
                instant(e.registeredAtMs), instant(e.lastSyncAtMs));
    }
}
