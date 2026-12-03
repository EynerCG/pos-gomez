package co.posgomez.local;

import co.posgomez.application.cash.ShiftService;
import co.posgomez.application.gold.GoldPorts;
import co.posgomez.application.purchase.PurchasePorts;
import co.posgomez.application.purchase.PurchaseService;
import co.posgomez.application.security.SecurityPorts;
import co.posgomez.application.smelting.SmeltingService;
import co.posgomez.application.sync.ChangeFeed;
import co.posgomez.application.sync.StationOrganization;
import co.posgomez.application.sync.StationRates;
import co.posgomez.application.sync.StationUpload;
import co.posgomez.domain.cash.Shift;
import co.posgomez.domain.common.Money;
import co.posgomez.domain.gold.BuyRate;
import co.posgomez.domain.gold.Karat;
import co.posgomez.domain.gold.Rounding;
import co.posgomez.domain.gold.Settings;
import co.posgomez.domain.purchase.Purchase;
import co.posgomez.domain.purchase.Seller;
import co.posgomez.domain.security.Branch;
import co.posgomez.domain.security.Role;
import co.posgomez.domain.security.Scope;
import co.posgomez.domain.security.User;
import co.posgomez.local.station.OutboxUploader;
import co.posgomez.local.station.StationConfig;
import co.posgomez.local.sync.Synchronizer;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The whole sync cycle of the station against a simulated cloud (a small HTTP server): download the
 * organization, upload the outbox, download rates and the changes of other stations of the branch, and keep the
 * changes the cloud rejects visible without blocking the rest.
 */
@SpringBootTest(properties = {"pos.sync.enabled=false", "server.port=0", "pos.station.id=01a23931-0000-7000-8000-000000000001", "pos.station.secret=y"})
class SyncCycleTest {

    static final Branch BRANCH = Branch.create("Centro", "");
    static final UUID STATION = UUID.randomUUID();
    static final UUID OTHER_STATION = UUID.randomUUID();
    static final Shift OTHER_SHIFT = Shift.open(BRANCH.id(), OTHER_STATION, Money.cop("10000"), null, Instant.now());
    static HttpServer cloud;
    static volatile JsonMapper json;
    static volatile String ownerHash;
    static volatile BuyRate rate18;
    static volatile Karat karat18;
    static volatile boolean rejectLots;
    static final List<StationUpload> received = new ArrayList<>();

    @DynamicPropertySource
    static void simulatedCloud(DynamicPropertyRegistry registry) throws IOException {
        Path folder = Files.createTempDirectory("pos-gomez-sync");
        registry.add("pos.data", folder::toString);
        cloud = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        cloud.createContext("/api/sync/organization", ex -> reply(ex, new StationOrganization(STATION, "S1", BRANCH,
                List.of(StationOrganization.StationUser.of(owner())))));
        cloud.createContext("/api/sync/rates", ex -> reply(ex, new StationRates(List.of(karat18), List.of(rate18),
                Settings.defaults(Instant.now()))));
        cloud.createContext("/api/sync/upload", ex -> {
            StationUpload upload = json.readValue(ex.getRequestBody().readAllBytes(), StationUpload.class);
            received.add(upload);
            List<UUID> accepted = new ArrayList<>();
            List<StationUpload.Rejection> rejected = new ArrayList<>();
            Stream.of(upload.shifts().stream().map(Shift::id), upload.sellers().stream().map(Seller::id),
                            upload.purchases().stream().map(Purchase::id), upload.cashMovements().stream().map(m -> m.id()))
                    .flatMap(s -> s).forEach(accepted::add);
            upload.ledgerMovements().forEach(m -> {
                if (rejectLots && m.type().name().equals("SMELTING")) {
                    rejected.add(new StationUpload.Rejection(m.id(), "Su lote fue rechazado"));
                } else {
                    accepted.add(m.id());
                }
            });
            upload.lots().forEach(l -> {
                if (rejectLots) {
                    rejected.add(new StationUpload.Rejection(l.id(), "Una pieza ya está en otro lote"));
                } else {
                    accepted.add(l.id());
                }
            });
            reply(ex, new StationUpload.Result(accepted, rejected));
        });
        cloud.createContext("/api/sync/changes", ex -> {
            boolean first = ex.getRequestURI().getQuery().contains("after=0");
            reply(ex, first ? new ChangeFeed.Download(3, new StationUpload(List.of(OTHER_SHIFT), null, null, null, null, null))
                    : new ChangeFeed.Download(3, new StationUpload(null, null, null, null, null, null)));
        });
        cloud.start();
        registry.add("pos.cloud.url", () -> "http://127.0.0.1:" + cloud.getAddress().getPort());
    }

    @AfterAll
    static void stopCloud() {
        cloud.stop(0);
    }

    static User owner() {
        return new User(UUID.fromString("00000000-0000-7000-8000-0000000000aa"), "owner", "Dueño", ownerHash, Role.OWNER,
                null, true, 0, null, Instant.parse("2026-12-01T00:00:00Z"));
    }

    static void reply(HttpExchange ex, Object body) throws IOException {
        byte[] bytes = json.writeValueAsString(body).getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json");
        ex.sendResponseHeaders(200, bytes.length);
        ex.getResponseBody().write(bytes);
        ex.close();
    }

    @Autowired JsonMapper mapper;
    @Autowired SecurityPorts.PasswordHasher hasher;
    @Autowired GoldPorts.KaratRepository karats;
    @Autowired Synchronizer synchronizer;
    @Autowired StationConfig.IdentityStore identity;
    @Autowired OutboxUploader outbox;
    @Autowired PurchasePorts.ShiftRepository shifts;
    @Autowired ShiftService shiftService;
    @Autowired PurchaseService purchases;
    @Autowired SmeltingService smelting;
    @Autowired TransactionTemplate transaction;

    @Test
    void fullCycleUploadsDownloadsAndKeepsRejectionsVisible() {
        json = mapper;
        ownerHash = hasher.hash("owner-password");
        karat18 = karats.byCode("18K").orElseThrow();
        rate18 = BuyRate.manual(karat18.id(), Money.cop("263700"), Rounding.NONE, "Nube", Instant.now(), null);

        // First cycle: the station learns who it is, gets the rate and the shift of the other station.
        synchronizer.sync();
        assertThat(identity.cursor()).isEqualTo(3);
        assertThat(shifts.byId(OTHER_SHIFT.id())).isPresent();
        // What came from another station is not queued to be uploaded again.
        assertThat(synchronizer.pending()).isZero();

        // It buys; the next cycle uploads everything and the outbox is empty.
        Scope who = Scope.of(owner());
        Purchase p = transaction.execute(s -> {
            shiftService.open(who, null, Money.cop("5000000"));
            return purchases.register(who, new PurchaseService.Request(UUID.randomUUID(), null,
                    new PurchaseService.SellerData(null, Seller.DocumentType.CC, "123456", "Luis", null, true),
                    List.of(new PurchaseService.LineData("Cadena", karat18.id(), new BigDecimal("10"), null, null))));
        });
        assertThat(p.number()).isEqualTo("S1-000001");
        assertThat(synchronizer.pending()).isEqualTo(5);
        synchronizer.sync();
        assertThat(synchronizer.pending()).isZero();
        assertThat(received.getLast().purchases()).extracting(Purchase::id).containsExactly(p.id());

        // A lot the cloud rejects (conflict) does not block the outbox and stays visible for review.
        rejectLots = true;
        transaction.executeWithoutResult(s -> smelting.create(who, null, List.of(p.lines().getFirst().id()), null));
        synchronizer.sync();
        assertThat(synchronizer.pending()).isZero();
        assertThat(synchronizer.rejected()).isEqualTo(2);
        assertThat(outbox.rejected()).isEqualTo(2);
    }
}
