package co.posgomez.domain.security;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * What each role can do. The scope (every branch or one) is decided by {@link Scope};
 * this matrix only says whether the action is allowed.
 */
public final class PermissionMatrix {

    private static final Map<Role, Set<Permission>> PERMISSIONS = Map.of(
            Role.OWNER, EnumSet.allOf(Permission.class),
            Role.ADMIN, EnumSet.of(
                    Permission.OPERATE,
                    Permission.ADJUST_PRICE_IN_RANGE,
                    Permission.SMELT_AND_SELL_LOTS,
                    Permission.VIEW_REPORTS));

    private PermissionMatrix() {
    }

    public static boolean allows(Role role, Permission permission) {
        return PERMISSIONS.get(role).contains(permission);
    }
}
