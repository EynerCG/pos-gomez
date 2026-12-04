package co.posgomez.application.purchase;

import co.posgomez.application.Fakes;
import co.posgomez.application.NotFoundException;
import co.posgomez.application.PurchaseFakes;
import co.posgomez.application.cash.ShiftService;
import co.posgomez.application.gold.RateService;
import co.posgomez.application.gold.SettingsService;
import co.posgomez.application.security.AuditLog;
import co.posgomez.application.sync.StationUpload;
import co.posgomez.domain.cash.CashMovement;
import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.common.Ids;
import co.posgomez.domain.common.Money;
import co.posgomez.domain.gold.Karat;
import co.posgomez.domain.purchase.Purchase;
import co.posgomez.domain.purchase.PurchaseLine;
import co.posgomez.domain.purchase.Seller;
import co.posgomez.domain.security.OutOfScopeException;
import co.posgomez.domain.security.PermissionDeniedException;
import co.posgomez.domain.security.Role;
import co.posgomez.domain.security.Scope;
import co.posgomez.domain.security.Station;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PurchaseServiceTest {

    final Fakes.TestClock clock = new Fakes.TestClock();
    final UUID branch = Ids.next();
    final UUID station = Ids.next();
    final Fakes.Karats karats = new Fakes.Karats();
    final Fakes.BuyRates rates = new Fakes.BuyRates();
    final AuditLog audit = new AuditLog(new Fakes.Audit(), clock);
    final SettingsService settings = new SettingsService(new Fakes.SettingsStore(), audit, clock);
    final RateService rateService = new RateService(karats, new Fakes.Quotes(), rates, settings, audit, clock);
    final PurchaseFakes.Shifts shifts = new PurchaseFakes.Shifts();
    final PurchaseFakes.Cash cash = new PurchaseFakes.Cash();
    final PurchaseFakes.Ledger ledger = new PurchaseFakes.Ledger();
    final PurchaseFakes.Sellers sellers = new PurchaseFakes.Sellers();
    final PurchaseFakes.Purchases purchases = new PurchaseFakes.Purchases();
    final PurchaseFakes.Changes changes = new PurchaseFakes.Changes();
    final PurchaseFakes.FixedPoint point = new PurchaseFakes.FixedPoint(branch, station, "C1");
    final ShiftService shiftService = new ShiftService(shifts, cash, point, audit, changes, clock);
    final PurchaseService service = new PurchaseService(sellers, purchases, cash, ledger, new PurchaseFakes.Numbers(),
            karats, rates, settings, shiftService, point, audit, changes, clock);

    final Scope owner = new Scope(Ids.next(), Role.OWNER, Optional.empty());
    final Scope admin = new Scope(Ids.next(), Role.ADMIN, Optional.of(branch));
    Karat k18;

    @BeforeEach
    void setUp() {
        k18 = rateService.createKarat(owner, "18K", "Oro 18 kilates", 750, 4);
        rateService.setManual(owner, k18.id(), Money.cop("263700"), "Pizarra");
    }

    PurchaseService.Request ring(UUID key, BigDecimal price) {
        return ring(key, price, price == null ? null : "Cliente frecuente");
    }

    PurchaseService.Request ring(UUID key, BigDecimal price, String reason) {
        return new PurchaseService.Request(key, null,
                new PurchaseService.SellerData(null, Seller.DocumentType.CC, "1.020.304.050", "Ana Pérez", "300", true),
                List.of(new PurchaseService.LineData("Anillo", k18.id(), new BigDecimal("5.20"), new BigDecimal("0.30"),
                        price, null, null, null, null, null, reason)));
    }

    @Test
    void buyingNeedsAnOpenShiftAndEnoughCash() {
        assertThatThrownBy(() -> service.register(admin, ring(Ids.next(), null))).isInstanceOf(BusinessRuleException.class);
        shiftService.open(admin, null, Money.cop("1000000"));
        // 4.90 g × 263,700 = 1,292,130 → 1,292,100: more than the 1,000,000 in the drawer.
        assertThatThrownBy(() -> service.register(admin, ring(Ids.next(), null))).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> shiftService.open(admin, null, Money.cop("1"))).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void purchasePaysCashRecordsTheLedgerAndIsIdempotent() {
        shiftService.open(admin, null, Money.cop("5000000"));
        UUID key = Ids.next();
        Purchase p = service.register(admin, ring(key, null));
        assertThat(p.number()).isEqualTo("C1-000001");
        assertThat(p.total().exact()).isEqualTo(Money.cop("1292130"));
        assertThat(p.paid()).isEqualTo(Money.cop("1292100"));
        assertThat(service.register(admin, ring(key, null)).id()).isEqualTo(p.id());
        assertThat(purchases.data).hasSize(1);

        ShiftService.Summary summary = shiftService.current(admin, null);
        assertThat(summary.expectedCash()).isEqualTo(Money.cop("3707900"));
        PurchasePorts.Balance vault = service.vault(admin, null).getFirst();
        assertThat(vault.grams()).isEqualByComparingTo("4.900");
        assertThat(vault.fineGrams()).isEqualByComparingTo("3.675");
        assertThat(changes.recorded).contains("SHIFT", "SELLER", "PURCHASE", "CASH_MOVEMENT", "LEDGER_MOVEMENT");

        // A second purchase reuses the seller found by document and gets the next number.
        Purchase second = service.register(admin, ring(Ids.next(), null));
        assertThat(second.sellerId()).isEqualTo(p.sellerId());
        assertThat(second.number()).isEqualTo("C1-000002");
        assertThat(service.findSeller(admin, Seller.DocumentType.CC, "1020304050")).isPresent();
        assertThat(service.receipt(admin, p.id()).seller().name()).isEqualTo("Ana Pérez");
        assertThat(service.latest(admin, null, 10)).hasSize(2);
    }

    @Test
    void priceAdjustmentWithinRangeForAdminAndBeyondOnlyOwner() {
        shiftService.open(owner, null, Money.cop("9000000"));
        // 3 % over 263,700 = 271,611: allowed for the admin.
        assertThat(service.register(admin, ring(Ids.next(), new BigDecimal("271611"))).lines().getFirst().pricePerGram())
                .isEqualTo(Money.cop("271611"));
        assertThatThrownBy(() -> service.register(admin, ring(Ids.next(), new BigDecimal("275000"))))
                .isInstanceOf(PermissionDeniedException.class);
        assertThat(service.register(owner, ring(Ids.next(), new BigDecimal("275000")))).isNotNull();
    }

    @Test
    void theLineKeepsTheBaseItWasPricedWithAndWhoChangedThePriceAndWhy() {
        shiftService.open(owner, null, Money.cop("9000000"));
        PurchaseLine atBase = service.register(admin, ring(Ids.next(), null)).lines().getFirst();
        assertThat(atBase.origin().rateId()).isNotNull();
        assertThat(atBase.origin().manual()).isFalse();
        assertThat(atBase.origin().adjustmentReason()).isNull();

        assertThatThrownBy(() -> service.register(admin, ring(Ids.next(), new BigDecimal("271611"), " ")))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("por qué");
        PurchaseLine adjusted = service.register(admin, ring(Ids.next(), new BigDecimal("271611"), "Cliente frecuente"))
                .lines().getFirst();
        assertThat(adjusted.origin().manual()).isTrue();
        assertThat(adjusted.origin().adjustedBy()).isEqualTo(admin.userId());
        assertThat(adjusted.origin().adjustmentReason()).isEqualTo("Cliente frecuente");
        assertThat(adjusted.origin().rateId()).isEqualTo(atBase.origin().rateId());
    }

    @Test
    void expiredRateOnlyWithTheOwner() {
        shiftService.open(owner, null, Money.cop("9000000"));
        clock.advance(Duration.ofHours(25));
        assertThatThrownBy(() -> service.register(admin, ring(Ids.next(), null))).isInstanceOf(PermissionDeniedException.class);
        assertThat(service.register(owner, ring(Ids.next(), null)).rateExpired()).isTrue();
    }

    @Test
    void sellerWithoutConsentIsRejected() {
        shiftService.open(admin, null, Money.cop("9000000"));
        PurchaseService.Request noConsent = new PurchaseService.Request(Ids.next(), null,
                new PurchaseService.SellerData(null, Seller.DocumentType.CC, "999888", "Luis", null, false),
                ring(Ids.next(), null).lines());
        assertThatThrownBy(() -> service.register(admin, noConsent)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void voidingReturnsCashAndGoldAndOnlyTheOwnerCanDoIt() {
        shiftService.open(admin, null, Money.cop("5000000"));
        Purchase p = service.register(admin, ring(Ids.next(), null));
        assertThatThrownBy(() -> service.voidPurchase(admin, p.id(), "Error")).isInstanceOf(PermissionDeniedException.class);

        Purchase voided = service.voidPurchase(owner, p.id(), "Error de pesaje");
        assertThat(voided.status()).isEqualTo(Purchase.Status.VOIDED);
        assertThat(shiftService.current(admin, null).expectedCash()).isEqualTo(Money.cop("5000000"));
        assertThat(service.vault(admin, null).getFirst().grams()).isEqualByComparingTo("0");
        assertThatThrownBy(() -> service.voidPurchase(owner, p.id(), "Otra")).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> service.get(owner, Ids.next())).isInstanceOf(NotFoundException.class);
    }

    @Test
    void manualCashMovementsAndClosingWithCashCount() {
        shiftService.open(admin, null, Money.cop("1000000"));
        shiftService.move(admin, null, CashMovement.Type.CASH_IN, Money.cop("500000"), "Del banco");
        assertThatThrownBy(() -> shiftService.move(admin, null, CashMovement.Type.CASH_OUT, Money.cop("2000000"), "Gasto"))
                .isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> shiftService.move(admin, null, CashMovement.Type.CASH_OUT, Money.cop("1"), " "))
                .isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> shiftService.move(admin, null, CashMovement.Type.PURCHASE_PAYMENT, Money.cop("1"), "x"))
                .isInstanceOf(BusinessRuleException.class);
        shiftService.move(admin, null, CashMovement.Type.CASH_OUT, Money.cop("100000"), "Almuerzo");

        ShiftService.Summary closed = shiftService.close(admin, null, Money.cop("1395000"));
        assertThat(closed.expectedCash()).isEqualTo(Money.cop("1400000"));
        assertThat(closed.shift().difference()).isEqualByComparingTo("-5000");
        assertThatThrownBy(() -> shiftService.current(admin, null)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void anotherBranchCannotOperateHere() {
        Scope otherAdmin = new Scope(Ids.next(), Role.ADMIN, Optional.of(Ids.next()));
        assertThatThrownBy(() -> shiftService.open(otherAdmin, null, Money.cop("1"))).isInstanceOf(OutOfScopeException.class);
    }

    @Test
    void cloudStoresTheStationUploadIdempotentlyAndOnlyForItsBranch() {
        shiftService.open(admin, null, Money.cop("5000000"));
        Purchase p = service.register(admin, ring(Ids.next(), null));
        StationUpload upload = new StationUpload(List.copyOf(shifts.data.values()), List.copyOf(sellers.data.values()),
                List.of(p), List.copyOf(cash.data.values()), List.copyOf(ledger.data.values()), null);

        PurchaseFakes.Shifts cloudShifts = new PurchaseFakes.Shifts();
        PurchaseFakes.Purchases cloudPurchases = new PurchaseFakes.Purchases();
        PurchaseFakes.Ledger cloudLedger = new PurchaseFakes.Ledger();
        StationUpload.Apply apply = new StationUpload.Apply(cloudShifts, new PurchaseFakes.Sellers(), cloudPurchases,
                new PurchaseFakes.Cash(), cloudLedger, new PurchaseFakes.Lots(), null);
        Station st = new Station(station, "Caja 1", branch, "C1", "hash", false, clock.instant(), null);

        assertThat(apply.apply(st, upload).accepted()).hasSize(5);
        apply.apply(st, upload);
        assertThat(cloudPurchases.data).hasSize(1);
        assertThat(cloudLedger.balances(branch).getFirst().grams()).isEqualByComparingTo("4.900");

        // A later void is applied; an old confirmed copy does not undo it.
        Purchase voided = p.voided("Error", owner.userId(), clock.instant());
        apply.apply(st, new StationUpload(null, null, List.of(voided), null, null, null));
        apply.apply(st, new StationUpload(null, null, List.of(p), null, null, null));
        assertThat(cloudPurchases.data.get(p.id()).status()).isEqualTo(Purchase.Status.VOIDED);

        Station other = new Station(Ids.next(), "Otra", Ids.next(), "C9", "hash", false, clock.instant(), null);
        assertThatThrownBy(() -> apply.apply(other, upload)).isInstanceOf(BusinessRuleException.class);
        assertThat(new StationUpload(null, null, null, null, null, null).isEmpty()).isTrue();
    }
}
