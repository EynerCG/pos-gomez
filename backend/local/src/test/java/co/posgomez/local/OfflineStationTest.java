package co.posgomez.local;

import co.posgomez.application.gold.GoldPorts;
import co.posgomez.application.gold.RateService;
import co.posgomez.application.security.AuthenticationFailedException;
import co.posgomez.application.security.SecurityPorts;
import co.posgomez.application.security.SessionService;
import co.posgomez.application.sync.ApplyOrganization;
import co.posgomez.application.sync.StationOrganization;
import co.posgomez.application.sync.StationRates;
import co.posgomez.domain.common.Grams;
import co.posgomez.domain.common.Money;
import co.posgomez.domain.gold.BuyRate;
import co.posgomez.domain.gold.Karat;
import co.posgomez.domain.gold.Rounding;
import co.posgomez.domain.gold.Settings;
import co.posgomez.domain.security.Branch;
import co.posgomez.domain.security.Role;
import co.posgomez.domain.security.User;
import co.posgomez.local.sync.Synchronizer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The station on a real SQLite, with no cloud reachable: it must keep working offline. */
@SpringBootTest(properties = {
        "pos.sync.enabled=false",
        "pos.cloud.url=http://127.0.0.1:9",
        "server.port=0"
})
class OfflineStationTest {

    @DynamicPropertySource
    static void temporaryDatabase(DynamicPropertyRegistry registry) throws Exception {
        Path folder = Files.createTempDirectory("pos-gomez-test");
        registry.add("pos.data", folder::toString);
    }

    @Autowired TransactionTemplate transaction;
    @Autowired ApplyOrganization applyOrganization;
    @Autowired SessionService sessions;
    @Autowired SecurityPorts.PasswordHasher hasher;
    @Autowired StationRates.Apply applyRates;
    @Autowired RateService rateService;
    @Autowired GoldPorts.KaratRepository karats;
    @Autowired Synchronizer synchronizer;

    @Test
    void signsInOfflineWithTheUsersDownloadedFromTheCloud() {
        Branch branch = Branch.create("Centro", "");
        User ana = User.create("ana", "Ana", hasher.hash("pass-ana"), Role.ADMIN, branch.id(), Instant.now());
        StationOrganization fromCloud = new StationOrganization(UUID.randomUUID(), "C1", branch,
                List.of(StationOrganization.StationUser.of(ana)));
        transaction.executeWithoutResult(s -> applyOrganization.apply(fromCloud));

        // The station has no internet in this test: the login is validated with what was stored.
        SessionService.Login login = transaction.execute(s -> sessions.login("ana", "pass-ana"));
        assertThat(login.user().role()).isEqualTo(Role.ADMIN);
        assertThat(login.access().value()).isNotBlank();

        // When the cloud stops sending her (deactivated), the station no longer lets her in.
        transaction.executeWithoutResult(s -> applyOrganization.apply(
                new StationOrganization(fromCloud.stationId(), "C1", branch, List.of())));
        assertThatThrownBy(() -> sessions.login("ana", "pass-ana")).isInstanceOf(AuthenticationFailedException.class);
    }

    @Test
    void quotesOfflineWithTheRateDownloadedFromTheCloud() {
        Karat k18 = karats.byCode("18K").orElseThrow();
        BuyRate rate = BuyRate.manual(k18.id(), Money.cop("263720.82"), Rounding.NONE, "Nube", Instant.now(), null);
        Settings settings = Settings.defaults(Instant.now());
        StationRates received = new StationRates(List.of(k18), List.of(rate), settings);
        transaction.executeWithoutResult(s -> applyRates.apply(received));
        // Syncing again does not duplicate the rate.
        transaction.executeWithoutResult(s -> applyRates.apply(received));

        RateService.Quote q = transaction.execute(s -> rateService.quote(k18.id(), Grams.of("4.37")));
        assertThat(q.total().exact()).isEqualTo(Money.cop("1152459.98"));
        assertThat(q.total().rounded()).isEqualTo(Money.cop("1152400"));
        assertThat(q.rateExpired()).isFalse();
        assertThat(rateService.history(k18.id(), 10)).hasSize(1);
    }

    @Test
    void syncWithoutInternetFailsWithoutBreakingAnything() {
        synchronizer.sync();
        assertThat(karats.all()).hasSize(7);
    }
}
