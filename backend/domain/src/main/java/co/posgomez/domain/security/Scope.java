package co.posgomez.domain.security;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Who is operating and over which branches. Every use case that reads or writes branch data checks it here:
 * the filter lives in the backend, not in the UI.
 *
 * @param branchId the admin's branch; empty for the owner, who sees them all
 */
public record Scope(UUID userId, Role role, Optional<UUID> branchId) {

    public Scope {
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(role, "role");
        Objects.requireNonNull(branchId, "branchId");
        if (role == Role.ADMIN && branchId.isEmpty()) {
            throw new IllegalArgumentException("An admin always has a branch");
        }
    }

    public static Scope of(User user) {
        return new Scope(user.id(), user.role(), Optional.ofNullable(user.branchId()));
    }

    public boolean allBranches() {
        return role == Role.OWNER;
    }

    public boolean includes(UUID branch) {
        return allBranches() || branchId.get().equals(branch);
    }

    /** Throws {@link PermissionDeniedException} when the role lacks the permission. */
    public void require(Permission permission) {
        if (!PermissionMatrix.allows(role, permission)) {
            throw new PermissionDeniedException("Tu rol no permite: " + permission);
        }
    }

    /** Throws {@link OutOfScopeException} when the branch is not visible to this user. */
    public void requireBranch(UUID branch) {
        if (!includes(branch)) {
            throw new OutOfScopeException();
        }
    }

    /** Requires both: the permission and that the branch is in scope. */
    public void require(Permission permission, UUID branch) {
        require(permission);
        requireBranch(branch);
    }
}
