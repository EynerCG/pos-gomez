package co.posgomez.application.sync;

import co.posgomez.application.security.SecurityPorts;
import co.posgomez.domain.security.User;

import java.time.Clock;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * On the station: stores the branch and users received from the cloud. Users that no longer arrive
 * (deactivated or moved to another branch) become inactive on the station and cannot sign in.
 * The station's failed attempts and lockout are kept: the cloud does not know them.
 */
public class ApplyOrganization {

    private final SecurityPorts.BranchRepository branches;
    private final SecurityPorts.UserRepository users;
    private final Clock clock;

    public ApplyOrganization(SecurityPorts.BranchRepository branches, SecurityPorts.UserRepository users, Clock clock) {
        this.branches = branches;
        this.users = users;
        this.clock = clock;
    }

    public void apply(StationOrganization organization) {
        branches.save(organization.branch());
        Set<UUID> received = organization.users().stream().map(StationOrganization.StationUser::id)
                .collect(Collectors.toSet());
        for (StationOrganization.StationUser u : organization.users()) {
            User fromCloud = u.toDomain();
            User local = users.byId(u.id()).orElse(null);
            if (local != null) {
                fromCloud = new User(fromCloud.id(), fromCloud.username(), fromCloud.name(), fromCloud.passwordHash(),
                        fromCloud.role(), fromCloud.branchId(), fromCloud.active(), local.failedAttempts(),
                        local.lockedUntil(), fromCloud.updatedAt());
            }
            users.save(fromCloud);
        }
        for (User local : users.all()) {
            if (!received.contains(local.id()) && local.active()) {
                users.save(local.withActive(false, clock.instant()));
            }
        }
    }
}
