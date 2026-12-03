package co.posgomez.server.organization;

import co.posgomez.application.security.AuditLog;
import co.posgomez.application.security.OrganizationService;
import co.posgomez.domain.security.AuditEntry;
import co.posgomez.domain.security.Branch;
import co.posgomez.domain.security.Role;
import co.posgomez.domain.security.Scope;
import co.posgomez.domain.security.Station;
import co.posgomez.domain.security.User;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Branches, users, stations and audit log. Only in the cloud: the station does not create users or branches
 * (it receives them on sync). Permissions and the branch filter are applied by {@link OrganizationService}.
 */
@RestController
@RequestMapping("/api")
class OrganizationController {

    private final OrganizationService organization;
    private final AuditLog audit;

    OrganizationController(OrganizationService organization, AuditLog audit) {
        this.organization = organization;
        this.audit = audit;
    }

    // ---------- Branches ----------

    @GetMapping("/branches")
    @Transactional(readOnly = true)
    List<Branch> branches(Scope who) {
        return organization.listBranches(who);
    }

    @GetMapping("/branches/{id}")
    @Transactional(readOnly = true)
    Branch branch(Scope who, @PathVariable UUID id) {
        return organization.branch(who, id);
    }

    @PostMapping("/branches")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    Branch createBranch(Scope who, @Valid @RequestBody NewBranch body) {
        return organization.createBranch(who, body.name(), body.address());
    }

    /** Renames, changes the address or deactivates a branch. */
    @PutMapping("/branches/{id}")
    @Transactional
    Branch updateBranch(Scope who, @PathVariable UUID id, @Valid @RequestBody BranchUpdate body) {
        return organization.updateBranch(who, id, body.name(), body.address(), body.active() == null || body.active());
    }

    // ---------- Users ----------

    @GetMapping("/users")
    @Transactional(readOnly = true)
    List<UserView> users(Scope who) {
        return organization.listUsers(who).stream().map(UserView::of).toList();
    }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    UserView createUser(Scope who, @Valid @RequestBody NewUser body) {
        return UserView.of(organization.createUser(who, body.username(), body.name(), body.password(), body.role(),
                body.branchId()));
    }

    @PostMapping("/users/{id}/active")
    @Transactional
    UserView setActive(Scope who, @PathVariable UUID id, @RequestParam boolean value) {
        return UserView.of(organization.setActive(who, id, value));
    }

    /** The owner gives a new password to a user who forgot theirs. */
    @PostMapping("/users/{id}/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    void resetPassword(Scope who, @PathVariable UUID id, @Valid @RequestBody PasswordReset body) {
        organization.resetPassword(who, id, body.newPassword());
    }

    // ---------- Stations ----------

    @GetMapping("/stations")
    @Transactional(readOnly = true)
    List<StationView> stations(Scope who) {
        return organization.listStations(who).stream().map(StationView::of).toList();
    }

    /** Returns the secret only once: it goes into the station configuration (POS_STATION_SECRET). */
    @PostMapping("/stations")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    RegisteredStation registerStation(Scope who, @Valid @RequestBody NewStation body) {
        OrganizationService.RegisteredStation r = organization.registerStation(who, body.name(), body.branchId(),
                body.prefix());
        return new RegisteredStation(StationView.of(r.station()), r.secret());
    }

    @PostMapping("/stations/{id}/revoke")
    @Transactional
    StationView revokeStation(Scope who, @PathVariable UUID id) {
        return StationView.of(organization.revokeStation(who, id));
    }

    // ---------- Audit log ----------

    @GetMapping("/audit")
    @Transactional(readOnly = true)
    List<AuditEntry> audit(Scope who, @RequestParam(defaultValue = "100") int limit, @RequestParam(defaultValue = "0") int page) {
        return audit.latest(who, page, limit);
    }

    record NewBranch(@NotBlank String name, String address) {
    }

    record BranchUpdate(@NotBlank String name, String address, Boolean active) {
    }

    record PasswordReset(@NotBlank String newPassword) {
    }

    record NewUser(@NotBlank String username, @NotBlank String name, @NotBlank String password, @NotNull Role role,
                   UUID branchId) {
    }

    record NewStation(@NotBlank String name, @NotNull UUID branchId, @NotBlank String prefix) {
    }

    /** Never exposes the password hash. */
    record UserView(UUID id, String username, String name, Role role, UUID branchId, boolean active,
                    Instant lockedUntil) {
        static UserView of(User u) {
            return new UserView(u.id(), u.username(), u.name(), u.role(), u.branchId(), u.active(), u.lockedUntil());
        }
    }

    /** Never exposes the secret hash. */
    record StationView(UUID id, String name, UUID branchId, String prefix, boolean revoked, Instant registeredAt,
                       Instant lastSyncAt) {
        static StationView of(Station s) {
            return new StationView(s.id(), s.name(), s.branchId(), s.prefix(), s.revoked(), s.registeredAt(),
                    s.lastSyncAt());
        }
    }

    record RegisteredStation(StationView station, String secret) {
    }
}
