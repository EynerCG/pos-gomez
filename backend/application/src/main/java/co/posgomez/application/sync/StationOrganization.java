package co.posgomez.application.sync;

import co.posgomez.domain.security.Branch;
import co.posgomez.domain.security.Role;
import co.posgomez.domain.security.Station;
import co.posgomez.domain.security.User;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * What the station downloads from the cloud about its organization: its branch, its receipt prefix and the
 * users who can sign in on it.
 */
public record StationOrganization(UUID stationId, String prefix, Branch branch, List<StationUser> users) {

    /** Includes the Argon2 hash: the station needs it to validate sign-ins offline. */
    public record StationUser(UUID id, String username, String name, String passwordHash, Role role, UUID branchId,
                              boolean active, Instant updatedAt) {

        public static StationUser of(User u) {
            return new StationUser(u.id(), u.username(), u.name(), u.passwordHash(), u.role(), u.branchId(), u.active(),
                    u.updatedAt());
        }

        public User toDomain() {
            return new User(id, username, name, passwordHash, role, branchId, active, 0, null, updatedAt);
        }
    }

    public static StationOrganization of(Station station, Branch branch, List<User> users) {
        return new StationOrganization(station.id(), station.prefix(), branch,
                users.stream().map(StationUser::of).toList());
    }
}
