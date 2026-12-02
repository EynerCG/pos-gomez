package co.posgomez.application.security;

import co.posgomez.application.Fakes;
import co.posgomez.application.NotFoundException;
import co.posgomez.application.sync.ApplyOrganization;
import co.posgomez.application.sync.StationOrganization;
import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.security.AuditEntry;
import co.posgomez.domain.security.Branch;
import co.posgomez.domain.security.OutOfScopeException;
import co.posgomez.domain.security.PermissionDeniedException;
import co.posgomez.domain.security.Role;
import co.posgomez.domain.security.Scope;
import co.posgomez.domain.security.Station;
import co.posgomez.domain.security.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SecurityServicesTest {

    final Fakes.TestClock clock = new Fakes.TestClock();
    final Fakes.Branches branches = new Fakes.Branches();
    final Fakes.Users users = new Fakes.Users();
    final Fakes.Sessions sessions = new Fakes.Sessions();
    final Fakes.Stations stations = new Fakes.Stations();
    final Fakes.Audit auditStore = new Fakes.Audit();
    final AuditLog audit = new AuditLog(auditStore, clock);
    final OrganizationService organization = new OrganizationService(branches, users, stations, sessions,
            new Fakes.Hasher(), audit, clock);
    final SessionService sessionService = new SessionService(users, sessions, new Fakes.Hasher(), new Fakes.Issuer(),
            clock);

    Scope owner;
    Branch north;
    Branch south;

    @BeforeEach
    void setUp() {
        owner = Scope.of(organization.setUpOwner("owner", "Dueño", "owner-password"));
        north = organization.createBranch(owner, "Norte", "Calle 1");
        south = organization.createBranch(owner, "Sur", "");
    }

    Scope admin(String username, Branch branch) {
        return Scope.of(organization.createUser(owner, username, username, "pass-" + username, Role.ADMIN, branch.id()));
    }

    // ---------- Setup and organization ----------

    @Test
    void setupIsNotRepeated() {
        assertThatThrownBy(() -> organization.setUpOwner("other", "Otro", "other-password"))
                .isInstanceOf(BusinessRuleException.class);
        assertThat(auditStore.data).extracting(AuditEntry::action).contains("SET_UP_OWNER", "CREATE_BRANCH");
    }

    @Test
    void shortPasswordsAndRepeatedUsernamesAreRejected() {
        assertThatThrownBy(() -> organization.createUser(owner, "ana", "Ana", "short", Role.ADMIN, north.id()))
                .isInstanceOf(BusinessRuleException.class);
        admin("ana", north);
        assertThatThrownBy(() -> admin("ANA", south)).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> organization.createUser(owner, "x1", "X", "long-password", Role.ADMIN, UUID.randomUUID()))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void adminSeesOnlyTheirBranchAndDoesNotManage() {
        Scope ana = admin("ana", north);
        admin("beto", south);

        assertThat(organization.listBranches(ana)).extracting(Branch::name).containsExactly("Norte");
        assertThat(organization.listBranches(owner)).hasSize(2);
        assertThat(organization.listUsers(ana)).extracting(User::username).containsExactly("ana");
        assertThat(organization.listUsers(owner)).hasSize(3);
        assertThat(organization.branch(ana, north.id()).name()).isEqualTo("Norte");
        assertThatThrownBy(() -> organization.branch(ana, south.id())).isInstanceOf(OutOfScopeException.class);
        assertThatThrownBy(() -> organization.branch(owner, UUID.randomUUID())).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> organization.createBranch(ana, "X", "")).isInstanceOf(PermissionDeniedException.class);
        assertThatThrownBy(() -> audit.latest(ana, 10)).isInstanceOf(PermissionDeniedException.class);
        assertThat(audit.latest(owner, 1000)).isNotEmpty();
    }

    @Test
    void deactivatingAUserClosesTheirSessionsAndBlocksLogin() {
        Scope ana = admin("ana", north);
        sessionService.login("ana", "pass-ana");
        assertThatThrownBy(() -> organization.setActive(owner, owner.userId(), false))
                .isInstanceOf(BusinessRuleException.class);

        organization.setActive(owner, ana.userId(), false);
        assertThat(sessions.data.values()).allMatch(SecurityPorts.Session::revoked);
        assertThatThrownBy(() -> sessionService.login("ana", "pass-ana")).isInstanceOf(AuthenticationFailedException.class);

        organization.setActive(owner, ana.userId(), true);
        assertThat(sessionService.login("ana", "pass-ana").user().username()).isEqualTo("ana");
    }

    @Test
    void changingPasswordRequiresTheCurrentOneAndClosesSessions() {
        Scope ana = admin("ana", north);
        assertThatThrownBy(() -> organization.changePassword(ana, "wrong", "new-password"))
                .isInstanceOf(AuthenticationFailedException.class);
        organization.changePassword(ana, "pass-ana", "new-password");
        assertThat(sessionService.login("ana", "new-password")).isNotNull();
        assertThatThrownBy(() -> sessionService.login("ana", "pass-ana")).isInstanceOf(AuthenticationFailedException.class);
    }

    // ---------- Sessions ----------

    @Test
    void unknownUserAndTemporaryLockout() {
        assertThatThrownBy(() -> sessionService.login("nobody", "x")).isInstanceOf(AuthenticationFailedException.class);
        admin("ana", north);
        for (int i = 0; i < User.MAX_ATTEMPTS; i++) {
            assertThatThrownBy(() -> sessionService.login("ana", "wrong")).isInstanceOf(AuthenticationFailedException.class);
        }
        assertThatThrownBy(() -> sessionService.login("ana", "pass-ana")).isInstanceOf(AuthenticationFailedException.class);
        clock.advance(User.LOCKOUT.plusSeconds(1));
        assertThat(sessionService.login("ana", "pass-ana").access().value()).isEqualTo("token-ana");
    }

    @Test
    void refreshRotatesTheTokenAndDetectsReuse() {
        SessionService.Login first = sessionService.login("owner", "owner-password");
        SessionService.Login second = sessionService.refresh(first.refreshToken());
        assertThat(second.refreshToken()).isNotEqualTo(first.refreshToken());

        assertThatThrownBy(() -> sessionService.refresh(first.refreshToken()))
                .isInstanceOf(AuthenticationFailedException.class);
        // The reuse also closed the new session.
        assertThatThrownBy(() -> sessionService.refresh(second.refreshToken()))
                .isInstanceOf(AuthenticationFailedException.class);
        assertThatThrownBy(() -> sessionService.refresh(null)).isInstanceOf(AuthenticationFailedException.class);
    }

    @Test
    void logoutAndExpiryInvalidateRefresh() {
        SessionService.Login a = sessionService.login("owner", "owner-password");
        sessionService.logout(a.refreshToken());
        assertThatThrownBy(() -> sessionService.refresh(a.refreshToken())).isInstanceOf(AuthenticationFailedException.class);

        SessionService.Login b = sessionService.login("owner", "owner-password");
        clock.advance(SessionService.REFRESH_DURATION.plus(Duration.ofMinutes(1)));
        assertThatThrownBy(() -> sessionService.refresh(b.refreshToken())).isInstanceOf(AuthenticationFailedException.class);
    }

    // ---------- Stations ----------

    @Test
    void registerAuthenticateAndRevokeAStation() {
        OrganizationService.RegisteredStation r = organization.registerStation(owner, "Caja 1", north.id(), " c1 ");
        assertThat(r.station().prefix()).isEqualTo("C1");
        assertThatThrownBy(() -> organization.registerStation(owner, "Otra", north.id(), "C1"))
                .isInstanceOf(BusinessRuleException.class);

        Station authenticated = organization.authenticateStation(r.station().id(), r.secret());
        assertThat(authenticated.lastSyncAt()).isEqualTo(clock.instant());
        assertThatThrownBy(() -> organization.authenticateStation(r.station().id(), "other"))
                .isInstanceOf(AuthenticationFailedException.class);
        assertThatThrownBy(() -> organization.authenticateStation(null, r.secret()))
                .isInstanceOf(AuthenticationFailedException.class);

        Scope ana = admin("ana", north);
        Scope beto = admin("beto", south);
        assertThat(organization.listStations(ana)).hasSize(1);
        assertThat(organization.listStations(beto)).isEmpty();
        assertThat(organization.usersForStation(authenticated)).extracting(User::username)
                .containsExactlyInAnyOrder("owner", "ana");
        assertThat(organization.branchOfStation(authenticated).name()).isEqualTo("Norte");

        assertThatThrownBy(() -> organization.revokeStation(ana, r.station().id()))
                .isInstanceOf(PermissionDeniedException.class);
        organization.revokeStation(owner, r.station().id());
        assertThatThrownBy(() -> organization.authenticateStation(r.station().id(), r.secret()))
                .isInstanceOf(AuthenticationFailedException.class);
    }

    @Test
    void stationKeepsUsersAndTheirLockoutAndDeactivatesMissingOnes() {
        Fakes.Branches stationBranches = new Fakes.Branches();
        Fakes.Users stationUsers = new Fakes.Users();
        ApplyOrganization apply = new ApplyOrganization(stationBranches, stationUsers, clock);
        User ana = organization.createUser(owner, "ana", "Ana", "pass-ana", Role.ADMIN, north.id());
        List<StationOrganization.StationUser> list = List.of(StationOrganization.StationUser.of(ana));

        apply.apply(new StationOrganization(UUID.randomUUID(), "C1", north, list));
        stationUsers.save(stationUsers.byId(ana.id()).orElseThrow().withFailedAttempt(clock.instant()));
        apply.apply(new StationOrganization(UUID.randomUUID(), "C1", north, list));
        assertThat(stationUsers.byId(ana.id()).orElseThrow().failedAttempts()).isEqualTo(1);

        apply.apply(new StationOrganization(UUID.randomUUID(), "C1", north, List.of()));
        assertThat(stationUsers.byId(ana.id()).orElseThrow().active()).isFalse();
        assertThat(stationBranches.byId(north.id())).isPresent();
    }
}
