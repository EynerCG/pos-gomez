package co.posgomez.domain.security;

import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.common.Ids;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SecurityDomainTest {

    private static final Instant NOW = Instant.parse("2026-12-01T15:00:00Z");
    private final UUID branchA = Ids.next();
    private final UUID branchB = Ids.next();

    @Test
    void ownerHasEveryPermissionAndAdminCannotSetRatesOrManage() {
        for (Permission p : Permission.values()) {
            assertThat(PermissionMatrix.allows(Role.OWNER, p)).as(p.name()).isTrue();
        }
        assertThat(PermissionMatrix.allows(Role.ADMIN, Permission.OPERATE)).isTrue();
        assertThat(PermissionMatrix.allows(Role.ADMIN, Permission.SMELT_AND_SELL_LOTS)).isTrue();
        assertThat(PermissionMatrix.allows(Role.ADMIN, Permission.SET_RATES)).isFalse();
        assertThat(PermissionMatrix.allows(Role.ADMIN, Permission.AUTHORIZE_EXCEPTIONS)).isFalse();
        assertThat(PermissionMatrix.allows(Role.ADMIN, Permission.MANAGE_SYSTEM)).isFalse();
        assertThat(PermissionMatrix.allows(Role.ADMIN, Permission.DECIDE_ALERTS)).isFalse();
        assertThat(PermissionMatrix.allows(Role.ADMIN, Permission.VIEW_AUDIT)).isFalse();
    }

    @Test
    void adminSeesOnlyTheirBranchAndOwnerSeesAll() {
        Scope admin = new Scope(Ids.next(), Role.ADMIN, Optional.of(branchA));
        Scope owner = new Scope(Ids.next(), Role.OWNER, Optional.empty());

        assertThat(admin.includes(branchA)).isTrue();
        assertThat(admin.includes(branchB)).isFalse();
        assertThat(owner.includes(branchB)).isTrue();
        assertThatThrownBy(() -> admin.require(Permission.OPERATE, branchB)).isInstanceOf(OutOfScopeException.class);
        assertThatThrownBy(() -> admin.require(Permission.SET_RATES)).isInstanceOf(PermissionDeniedException.class);
        assertThatThrownBy(() -> new Scope(Ids.next(), Role.ADMIN, Optional.empty()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void roleAndBranchRules() {
        assertThatThrownBy(() -> User.create("ana", "Ana", "h", Role.ADMIN, null, NOW))
                .isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> User.create("eyner", "Eyner", "h", Role.OWNER, branchA, NOW))
                .isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> User.create("a b", "X", "h", Role.OWNER, null, NOW))
                .isInstanceOf(BusinessRuleException.class);
        assertThat(User.create("  Ana.Gomez ", "Ana", "h", Role.ADMIN, branchA, NOW).username()).isEqualTo("ana.gomez");
        assertThatThrownBy(() -> Branch.create(" ", "")).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void fiveFailedAttemptsLockForFifteenMinutes() {
        User u = User.create("ana", "Ana", "h", Role.ADMIN, branchA, NOW);
        for (int i = 0; i < User.MAX_ATTEMPTS - 1; i++) {
            u = u.withFailedAttempt(NOW);
            assertThat(u.isLocked(NOW)).isFalse();
        }
        u = u.withFailedAttempt(NOW);
        assertThat(u.isLocked(NOW)).isTrue();
        assertThat(u.isLocked(NOW.plus(User.LOCKOUT))).isFalse();
        assertThat(u.withSuccessfulLogin(NOW).failedAttempts()).isZero();
    }

    @Test
    void validStationPrefix() {
        assertThat(Station.create("Caja 1", branchA, "C01", "hash", NOW).revoked()).isFalse();
        assertThatThrownBy(() -> Station.create("Caja 1", branchA, "c-1", "hash", NOW))
                .isInstanceOf(BusinessRuleException.class);
    }
}
