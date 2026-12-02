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
import co.posgomez.application.cash.ShiftService;
import co.posgomez.application.purchase.PurchaseService;
import co.posgomez.domain.purchase.Purchase;
import co.posgomez.domain.purchase.Seller;
import co.posgomez.domain.security.Scope;
import co.posgomez.local.station.OutboxUploader;
import co.posgomez.local.station.StationConfig;
import co.posgomez.local.sync.Synchronizer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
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
    @Autowired StationConfig.IdentityStore identity;
    @Autowired ShiftService shifts;
    @Autowired PurchaseService purchases;
    @Autowired OutboxUploader outbox;
    @Autowired co.posgomez.application.smelting.SmeltingService smelting;

    @Test
    void buysOfflineAndLeavesEverythingInTheOutbox() {
        Branch branch = Branch.create("Centro", "");
        User owner = User.create("owner", "Dueño", hasher.hash("owner-password"), Role.OWNER, null, Instant.now());
        StationOrganization organization = new StationOrganization(UUID.randomUUID(), "C7", branch,
                List.of(StationOrganization.StationUser.of(owner)));
        Karat k18 = karats.byCode("18K").orElseThrow();
        BuyRate rate = BuyRate.manual(k18.id(), Money.cop("263700"), Rounding.NONE, "Nube", Instant.now(), null);
        transaction.executeWithoutResult(s -> {
            applyOrganization.apply(organization);
            identity.save(organization);
            applyRates.apply(new StationRates(List.of(k18), List.of(rate), Settings.defaults(Instant.now())));
        });
        Scope who = Scope.of(owner);

        Purchase p = transaction.execute(s -> {
            shifts.open(who, null, Money.cop("5000000"));
            return purchases.register(who, new PurchaseService.Request(UUID.randomUUID(), null,
                    new PurchaseService.SellerData(null, Seller.DocumentType.CC, "123456", "Luis", null, true),
                    List.of(new PurchaseService.LineData("Cadena", k18.id(), new BigDecimal("10"), null, null))));
        });
        assertThat(p.number()).isEqualTo("C7-000001");
        assertThat(p.stationId()).isEqualTo(organization.stationId());
        // Shift, seller, purchase, cash payment and ledger inflow wait to be uploaded.
        assertThat(outbox.pending()).isEqualTo(5);

        // The item goes into a crucible lot offline: the lot and the ledger outflow are queued too.
        transaction.executeWithoutResult(s -> smelting.create(who, null, List.of(p.lines().getFirst().id()), null));
        assertThat(outbox.pending()).isEqualTo(7);

        // No internet: the sync fails without losing anything.
        synchronizer.sync();
        assertThat(outbox.pending()).isEqualTo(7);
    }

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
        int before = rateService.history(k18.id(), 100).size();
        transaction.executeWithoutResult(s -> applyRates.apply(received));
        // Syncing again does not duplicate the rate.
        transaction.executeWithoutResult(s -> applyRates.apply(received));

        RateService.Quote q = transaction.execute(s -> rateService.quote(k18.id(), Grams.of("4.37")));
        assertThat(q.total().exact()).isEqualTo(Money.cop("1152459.98"));
        assertThat(q.total().rounded()).isEqualTo(Money.cop("1152400"));
        assertThat(q.rateExpired()).isFalse();
        assertThat(rateService.history(k18.id(), 100)).hasSize(before + 1);
    }

    @Test
    void syncWithoutInternetFailsWithoutBreakingAnything() {
        synchronizer.sync();
        assertThat(karats.all()).hasSize(7);
    }
}
