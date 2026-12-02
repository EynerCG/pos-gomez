package co.posgomez.application.security;

import co.posgomez.application.NotFoundException;
import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.security.Branch;
import co.posgomez.domain.security.OutOfScopeException;
import co.posgomez.domain.security.Permission;
import co.posgomez.domain.security.Role;
import co.posgomez.domain.security.Scope;
import co.posgomez.domain.security.Station;
import co.posgomez.domain.security.User;

import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Branches, users and stations. Only the owner creates or changes them; an admin only sees their own branch.
 * Every change goes to the audit log.
 */
public class OrganizationService {

    static final int MIN_PASSWORD_LENGTH = 8;
    private static final String NOT_FOUND = "No encontrado";

    private final SecurityPorts.BranchRepository branches;
    private final SecurityPorts.UserRepository users;
    private final SecurityPorts.StationRepository stations;
    private final SecurityPorts.SessionRepository sessions;
    private final SecurityPorts.PasswordHasher hasher;
    private final AuditLog audit;
    private final Clock clock;

    public OrganizationService(SecurityPorts.BranchRepository branches, SecurityPorts.UserRepository users,
                               SecurityPorts.StationRepository stations, SecurityPorts.SessionRepository sessions,
                               SecurityPorts.PasswordHasher hasher, AuditLog audit, Clock clock) {
        this.branches = branches;
        this.users = users;
        this.stations = stations;
        this.sessions = sessions;
        this.hasher = hasher;
        this.audit = audit;
        this.clock = clock;
    }

    // ---------- Setup ----------

    /** Creates the first owner. Only works while no user exists. */
    public User setUpOwner(String username, String name, String password) {
        if (users.any()) {
            throw new BusinessRuleException("El sistema ya tiene usuarios: la instalación inicial no se repite");
        }
        validatePassword(password);
        User owner = User.create(username, name, hasher.hash(password), Role.OWNER, null, clock.instant());
        users.save(owner);
        audit.record(null, null, "SET_UP_OWNER", "user", owner.id(), "Usuario " + owner.username());
        return owner;
    }

    // ---------- Branches ----------

    public Branch createBranch(Scope who, String name, String address) {
        who.require(Permission.MANAGE_SYSTEM);
        Branch branch = Branch.create(name, address);
        branches.save(branch);
        audit.record(who, branch.id(), "CREATE_BRANCH", "branch", branch.id(), branch.name());
        return branch;
    }

    public List<Branch> listBranches(Scope who) {
        return branches.all().stream().filter(b -> who.includes(b.id()))
                .sorted(Comparator.comparing(Branch::name)).toList();
    }

    public Branch branch(Scope who, UUID id) {
        Branch branch = branches.byId(id).orElseThrow(() -> new NotFoundException(NOT_FOUND));
        who.requireBranch(branch.id());
        return branch;
    }

    /** Renames, changes the address or deactivates a branch. A deactivated branch cannot operate. */
    public Branch updateBranch(Scope who, UUID id, String name, String address, boolean active) {
        who.require(Permission.MANAGE_SYSTEM);
        Branch current = branches.byId(id).orElseThrow(() -> new NotFoundException(NOT_FOUND));
        Branch updated = new Branch(current.id(), name, address, active);
        branches.save(updated);
        audit.record(who, id, "UPDATE_BRANCH", "branch", id, current.name() + " → " + updated.name()
                + (active ? "" : " (desactivada)"));
        return updated;
    }

    // ---------- Users ----------

    public User createUser(Scope who, String username, String name, String password, Role role, UUID branchId) {
        who.require(Permission.MANAGE_SYSTEM);
        validatePassword(password);
        if (branchId != null) {
            branches.byId(branchId).filter(Branch::active)
                    .orElseThrow(() -> new BusinessRuleException("La sede no existe o está inactiva"));
        }
        if (users.byUsername(User.normalize(username)).isPresent()) {
            throw new BusinessRuleException("Ya existe un usuario con ese nombre de ingreso");
        }
        User created = User.create(username, name, hasher.hash(password), role, branchId, clock.instant());
        users.save(created);
        audit.record(who, branchId, "CREATE_USER", "user", created.id(), created.username() + " como " + role);
        return created;
    }

    /** The owner sees everyone; an admin only the users of their branch. */
    public List<User> listUsers(Scope who) {
        return users.all().stream()
                .filter(u -> who.allBranches() || (u.branchId() != null && who.includes(u.branchId())))
                .sorted(Comparator.comparing(User::username)).toList();
    }

    public User setActive(Scope who, UUID userId, boolean active) {
        who.require(Permission.MANAGE_SYSTEM);
        User user = users.byId(userId).orElseThrow(() -> new NotFoundException(NOT_FOUND));
        if (user.id().equals(who.userId()) && !active) {
            throw new BusinessRuleException("No puedes desactivar tu propio usuario");
        }
        User changed = user.withActive(active, clock.instant());
        users.save(changed);
        if (!active) {
            sessions.revokeAll(user.id());
        }
        audit.record(who, user.branchId(), active ? "ACTIVATE_USER" : "DEACTIVATE_USER", "user", user.id(),
                user.username());
        return changed;
    }

    /** Each user changes their own password; their other sessions are closed. */
    public void changePassword(Scope who, String current, String next) {
        User user = users.byId(who.userId()).orElseThrow(() -> new NotFoundException(NOT_FOUND));
        if (current == null || !hasher.matches(current, user.passwordHash())) {
            throw new AuthenticationFailedException("La contraseña actual no es correcta");
        }
        validatePassword(next);
        users.save(user.withPassword(hasher.hash(next), clock.instant()));
        sessions.revokeAll(user.id());
        audit.record(who, user.branchId(), "CHANGE_PASSWORD", "user", user.id(), user.username());
    }

    /** The owner gives a new password to a user who forgot theirs; their sessions are closed. */
    public void resetPassword(Scope who, UUID userId, String newPassword) {
        who.require(Permission.MANAGE_SYSTEM);
        User user = users.byId(userId).orElseThrow(() -> new NotFoundException(NOT_FOUND));
        validatePassword(newPassword);
        users.save(user.withPassword(hasher.hash(newPassword), clock.instant()));
        sessions.revokeAll(user.id());
        audit.record(who, user.branchId(), "RESET_PASSWORD", "user", user.id(), user.username());
    }

    // ---------- Stations ----------

    /** Registration result: the plain secret is shown only once, to configure the station. */
    public record RegisteredStation(Station station, String secret) {
    }

    public RegisteredStation registerStation(Scope who, String name, UUID branchId, String prefix) {
        who.require(Permission.MANAGE_SYSTEM);
        branches.byId(branchId).filter(Branch::active)
                .orElseThrow(() -> new BusinessRuleException("La sede no existe o está inactiva"));
        String normalizedPrefix = prefix == null ? "" : prefix.strip().toUpperCase(Locale.ROOT);
        if (stations.prefixExists(normalizedPrefix)) {
            throw new BusinessRuleException("Ya hay una caja con el prefijo " + normalizedPrefix);
        }
        String secret = Secrets.generate();
        Station station = Station.create(name, branchId, normalizedPrefix, Secrets.hash(secret), clock.instant());
        stations.save(station);
        audit.record(who, branchId, "REGISTER_STATION", "station", station.id(), station.name() + " " + station.prefix());
        return new RegisteredStation(station, secret);
    }

    public List<Station> listStations(Scope who) {
        return stations.all().stream().filter(s -> who.includes(s.branchId()))
                .sorted(Comparator.comparing(Station::prefix)).toList();
    }

    public Station revokeStation(Scope who, UUID id) {
        who.require(Permission.MANAGE_SYSTEM);
        Station station = stations.byId(id).orElseThrow(() -> new NotFoundException(NOT_FOUND));
        Station revoked = station.revoke();
        stations.save(revoked);
        audit.record(who, station.branchId(), "REVOKE_STATION", "station", station.id(), station.name());
        return revoked;
    }

    /**
     * Identifies the station that syncs. A revoked station or a wrong secret is rejected.
     * Records the time of the last sync.
     */
    public Station authenticateStation(UUID id, String secret) {
        Station station = id == null ? null : stations.byId(id).orElse(null);
        if (station == null || station.revoked() || secret == null
                || !Secrets.equal(station.secretHash(), Secrets.hash(secret))) {
            throw new AuthenticationFailedException("Caja no autorizada");
        }
        Station updated = station.withSync(clock.instant());
        stations.save(updated);
        return updated;
    }

    /** Users a station needs to let people sign in offline: those of its branch and the owners. */
    public List<User> usersForStation(Station station) {
        return users.all().stream()
                .filter(u -> u.role() == Role.OWNER || station.branchId().equals(u.branchId()))
                .toList();
    }

    public Branch branchOfStation(Station station) {
        return branches.byId(station.branchId()).orElseThrow(OutOfScopeException::new);
    }

    private static void validatePassword(String password) {
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw new BusinessRuleException("La contraseña debe tener al menos " + MIN_PASSWORD_LENGTH + " caracteres");
        }
    }
}
