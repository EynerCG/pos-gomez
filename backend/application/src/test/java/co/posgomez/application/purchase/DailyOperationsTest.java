package co.posgomez.application.purchase;

import co.posgomez.domain.gold.Settings;
import co.posgomez.application.Fakes;
import co.posgomez.application.PurchaseFakes;
import co.posgomez.application.cash.ShiftService;
import co.posgomez.application.gold.RateService;
import co.posgomez.application.gold.SettingsService;
import co.posgomez.application.security.AuditLog;
import co.posgomez.application.security.AuthenticationFailedException;
import co.posgomez.application.security.OrganizationService;
import co.posgomez.application.security.SessionService;
import co.posgomez.application.smelting.SmeltingService;
import co.posgomez.application.sync.StationUpload;
import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.common.Ids;
import co.posgomez.domain.common.Money;
import co.posgomez.domain.gold.Karat;
import co.posgomez.domain.purchase.Purchase;
import co.posgomez.domain.purchase.PurchaseLine;
import co.posgomez.domain.purchase.Seller;
import co.posgomez.domain.security.Branch;
import co.posgomez.domain.security.OutOfScopeException;
import co.posgomez.domain.security.PermissionDeniedException;
import co.posgomez.domain.security.Role;
import co.posgomez.domain.security.Scope;
import co.posgomez.domain.security.Station;
import co.posgomez.domain.smelting.SmeltingLot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Day-to-day operations added after milestone 10: history, undo, corrections and numbering. */
class DailyOperationsTest {

    final Fakes.TestClock clock = new Fakes.TestClock();
    final Fakes.Branches branches = new Fakes.Branches();
    final Fakes.Users users = new Fakes.Users();
    final Fakes.Sessions sessions = new Fakes.Sessions();
    final AuditLog audit = new AuditLog(new Fakes.Audit(), clock);
    final OrganizationService organization = new OrganizationService(branches, users, new Fakes.Stations(), sessions,
            new Fakes.Hasher(), audit, clock);
    final SessionService sessionService = new SessionService(users, sessions, new Fakes.Hasher(), new Fakes.Issuer(),
            clock);
    final Fakes.Karats karats = new Fakes.Karats();
    final Fakes.BuyRates rates = new Fakes.BuyRates();
    final SettingsService settings = new SettingsService(new Fakes.SettingsStore(), audit, clock);
    final RateService rateService = new RateService(karats, new Fakes.Quotes(), rates, settings, audit, clock);
    final PurchaseFakes.Purchases purchases = new PurchaseFakes.Purchases();
    final PurchaseFakes.Sellers sellers = new PurchaseFakes.Sellers();
    final PurchaseFakes.Ledger ledger = new PurchaseFakes.Ledger();
    final PurchaseFakes.Shifts shiftStore = new PurchaseFakes.Shifts();
    final PurchaseFakes.Cash cash = new PurchaseFakes.Cash();
    final PurchaseFakes.Lots lots = new PurchaseFakes.Lots();
    final PurchaseFakes.Numbers numbers = new PurchaseFakes.Numbers();
    final PurchaseFakes.Changes changes = new PurchaseFakes.Changes();

    Scope owner;
    Branch branch;
    PurchaseFakes.FixedPoint point;
    ShiftService shifts;
    PurchaseService purchaseService;
    SmeltingService smelting;
    NumberingService numbering;
    Karat k18;

    @BeforeEach
    void setUp() {
        owner = Scope.of(organization.setUpOwner("owner", "Dueño", "owner-password"));
        branch = organization.createBranch(owner, "Centro", "");
        point = new PurchaseFakes.FixedPoint(branch.id(), null, "C1");
        shifts = new ShiftService(shiftStore, cash, point, audit, changes, clock);
        purchaseService = new PurchaseService(sellers, purchases, cash, ledger, numbers, karats, rates, settings, shifts,
                point, audit, changes, clock);
        smelting = new SmeltingService(lots, purchases, ledger, numbers, settings, point, audit, changes, clock);
        numbering = new NumberingService(numbers, purchases, lots, point, settings, audit, clock);
        k18 = rateService.createKarat(owner, "18K", "Oro 18 kilates", 750, 4);
        rateService.setManual(owner, k18.id(), Money.cop("263700"), null);
        shifts.open(owner, null, Money.cop("9000000"));
    }

    Purchase buy(PurchaseService.LineData line) {
        return purchaseService.register(owner, new PurchaseService.Request(UUID.randomUUID(), null,
                new PurchaseService.SellerData(null, Seller.DocumentType.CC, "1020304050", "Ana Pérez", "300", true),
                List.of(line)));
    }

    @Test
    void aPurityBetweenKaratsIsPricedFromTheBaseAndKeptExact() {
        Karat k14 = rateService.createKarat(owner, "14K", "Oro 14 kilates", 585, 3);
        rateService.setManual(owner, k14.id(), Money.cop("205600"), null);
        Purchase p = buy(new PurchaseService.LineData(null, k18.id(), new BigDecimal("2"), null, null,
                PurchaseLine.GoldType.LOOSE, null, null, 650));
        PurchaseLine line = p.lines().getFirst();
        assertThat(line.karatCode()).isEqualTo("650");
        assertThat(line.purity().thousandths()).isEqualTo(650);
        // 205,600 + 65/165 × 58,100 = 228,487.88, rounded down to the hundred.
        assertThat(line.ratePricePerGram().amount()).isEqualByComparingTo("228400");
        assertThat(line.pricePerGram()).isEqualTo(line.ratePricePerGram());
    }

    @Test
    void aDiscountInPercentIsTakenFromTheGrossWeight() {
        Purchase p = buy(new PurchaseService.LineData(null, k18.id(), new BigDecimal("20"), null, null,
                PurchaseLine.GoldType.LOOSE, null, null, null, new BigDecimal("2.5")));
        PurchaseLine line = p.lines().getFirst();
        assertThat(line.deductionGrams()).isEqualByComparingTo("0.500");
        assertThat(line.netGrams().value()).isEqualByComparingTo("19.500");
    }

    @Test
    void looseGoldIsTheDefaultAndJewelryCarriesPieces() {
        Purchase loose = buy(new PurchaseService.LineData(null, k18.id(), new BigDecimal("8"), null, null));
        assertThat(loose.lines().getFirst().goldType()).isEqualTo(PurchaseLine.GoldType.LOOSE);
        assertThat(loose.lines().getFirst().description()).isEqualTo("Oro");
        Purchase rings = buy(new PurchaseService.LineData("Anillos", k18.id(), new BigDecimal("12.4"),
                new BigDecimal("0.4"), null, PurchaseLine.GoldType.SMELTED, 3));
        assertThat(rings.lines().getFirst().pieces()).isEqualTo(3);
    }

    @Test
    void shiftHistoryKeepsTheCashCountOfClosedShifts() {
        shifts.close(owner, null, Money.cop("8990000"));
        shifts.open(owner, null, Money.cop("1000000"));
        List<ShiftService.Summary> history = shifts.history(owner, branch.id(), 10);
        assertThat(history).hasSize(2);
        ShiftService.Summary closed = history.stream().filter(s -> !s.shift().isOpen()).findFirst().orElseThrow();
        assertThat(closed.expectedCash()).isEqualTo(Money.cop("9000000"));
        assertThat(closed.shift().difference()).isEqualByComparingTo("-10000");
        assertThat(shifts.get(owner, closed.shift().id()).shift().id()).isEqualTo(closed.shift().id());
        Scope other = new Scope(Ids.next(), Role.ADMIN, Optional.of(Ids.next()));
        assertThatThrownBy(() -> shifts.get(other, closed.shift().id())).isInstanceOf(OutOfScopeException.class);
    }

    @Test
    void aLotMadeByMistakeIsUndoneAndItsItemsGoBackToTheVault() {
        Purchase p = buy(new PurchaseService.LineData(null, k18.id(), new BigDecimal("8"), null, null));
        UUID line = p.lines().getFirst().id();
        SmeltingLot lot = smelting.create(owner, null, List.of(line), null).lot();
        assertThat(smelting.available(owner, null)).isEmpty();

        SmeltingLot cancelled = smelting.cancel(owner, lot.id(), "Pieza equivocada").lot();
        assertThat(cancelled.status()).isEqualTo(SmeltingLot.Status.CANCELLED);
        assertThat(smelting.available(owner, null)).hasSize(1);
        assertThat(ledger.balances(branch.id()).getFirst().grams()).isEqualByComparingTo("8.000");
        // The purchase can be voided again now that it is back in the vault.
        assertThat(purchaseService.voidPurchase(owner, p.id(), "Error").status()).isEqualTo(Purchase.Status.VOIDED);

        // In the cloud, a cancelled lot uploaded by a station releases its items too.
        Purchase q = buy(new PurchaseService.LineData(null, k18.id(), new BigDecimal("2"), null, null));
        SmeltingLot other = smelting.create(owner, null, List.of(q.lines().getFirst().id()), null).lot();
        StationUpload.Apply apply = new StationUpload.Apply(shiftStore, sellers, purchases, cash, ledger, lots, null);
        Station station = new Station(Ids.next(), "Caja", branch.id(), "C1", "h", false, clock.instant(), null);
        apply.apply(station, new StationUpload(null, null, null, null, null,
                List.of(other.cancelled("Error", null, clock.instant()))));
        assertThat(purchases.lotOfLine(q.lines().getFirst().id())).isEmpty();
    }

    @Test
    void ownerResetsAPasswordAndEditsABranch() {
        organization.createUser(owner, "ana", "Ana", "pass-of-ana", Role.ADMIN, branch.id());
        UUID ana = users.byUsername("ana").orElseThrow().id();
        sessionService.login("ana", "pass-of-ana");
        organization.resetPassword(owner, ana, "new-password");
        assertThat(sessions.data.values()).allMatch(s -> s.revoked() || !s.userId().equals(ana));
        assertThat(sessionService.login("ana", "new-password")).isNotNull();
        assertThatThrownBy(() -> sessionService.login("ana", "pass-of-ana")).isInstanceOf(AuthenticationFailedException.class);
        Scope anaScope = Scope.of(users.byId(ana).orElseThrow());
        assertThatThrownBy(() -> organization.resetPassword(anaScope, ana, "whatever-1"))
                .isInstanceOf(PermissionDeniedException.class);

        Branch renamed = organization.updateBranch(owner, branch.id(), "Centro Medellín", "Cra 50", false);
        assertThat(renamed.active()).isFalse();
        assertThat(organization.branch(owner, branch.id()).name()).isEqualTo("Centro Medellín");
        assertThatThrownBy(() -> organization.createUser(owner, "beto", "Beto", "pass-of-beto", Role.ADMIN, branch.id()))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void sellersAreSearchedAndCorrected() {
        buy(new PurchaseService.LineData(null, k18.id(), new BigDecimal("1"), null, null));
        Seller ana = purchaseService.searchSellers(owner, "pérez", 10).getFirst();
        assertThat(purchaseService.searchSellers(owner, "10203", 10)).hasSize(1);
        assertThatThrownBy(() -> purchaseService.searchSellers(owner, "a", 10)).isInstanceOf(BusinessRuleException.class);
        Seller fixed = purchaseService.updateSeller(owner, ana.id(), "Ana María Pérez", "3009998888");
        assertThat(fixed.documentNumber()).isEqualTo("1020304050");
        assertThat(sellers.byId(ana.id()).orElseThrow().phone()).isEqualTo("3009998888");
    }

    @Test
    void numberingContinuesFromPaperAndRepairsAfterAnOldBackup() {
        assertThat(numbering.status(owner, null).nextPurchase()).isEqualTo(1);
        numbering.setNextPurchaseNumber(owner, null, 4521);
        Purchase p = buy(new PurchaseService.LineData(null, k18.id(), new BigDecimal("1"), null, null));
        assertThat(p.number()).isEqualTo("C1-004521");
        assertThatThrownBy(() -> numbering.setNextPurchaseNumber(owner, null, 4521))
                .isInstanceOf(BusinessRuleException.class);

        // An old backup brought the counter back: the repair raises it to the highest stored number.
        numbers.setLast("C1", 10);
        smelting.create(owner, null, List.of(p.lines().getFirst().id()), null);
        numbers.setLast("C1L", 0);
        NumberingService.Status repaired = numbering.repair(owner, null);
        assertThat(repaired.nextPurchase()).isEqualTo(4522);
        assertThat(repaired.nextLot()).isEqualTo(2);
        Scope admin = new Scope(Ids.next(), Role.ADMIN, Optional.of(branch.id()));
        assertThatThrownBy(() -> numbering.repair(admin, null)).isInstanceOf(PermissionDeniedException.class);
    }

    Purchase buyFrom(String document, String name) {
        return purchaseService.register(owner, new PurchaseService.Request(UUID.randomUUID(), null,
                new PurchaseService.SellerData(null, Seller.DocumentType.CC, document, name, "", true),
                List.of(new PurchaseService.LineData(null, k18.id(), new BigDecimal("1"), null, null))));
    }

    @Test
    void duplicateSellersAreMergedHereAndOnTheStations() {
        Purchase right = buyFrom("1020304050", "Ana Pérez");
        // Typed wrong at another counter: a second seller for the same person.
        Purchase typo = buyFrom("1020304500", "Ana Perez");
        UUID survivor = right.sellerId();
        UUID duplicate = typo.sellerId();
        assertThat(duplicate).isNotEqualTo(survivor);

        Seller kept = purchaseService.mergeSellers(owner, survivor, duplicate);
        assertThat(kept.id()).isEqualTo(survivor);
        assertThat(purchases.byId(typo.id()).orElseThrow().sellerId()).isEqualTo(survivor);
        assertThat(sellers.byId(duplicate).orElseThrow().mergedInto()).isEqualTo(survivor);
        // The duplicate is no longer found, and its document leads to the survivor.
        assertThat(purchaseService.searchSellers(owner, "Ana", 10)).extracting(Seller::id).containsExactly(survivor);
        assertThat(purchaseService.findSeller(owner, Seller.DocumentType.CC, "1020304500").orElseThrow().id())
                .isEqualTo(survivor);
        assertThat(buyFrom("1020304500", "Ana Perez").sellerId()).isEqualTo(survivor);
        assertThat(purchaseService.register(owner, new PurchaseService.Request(UUID.randomUUID(), null,
                new PurchaseService.SellerData(duplicate, null, null, null, null, false),
                List.of(new PurchaseService.LineData(null, k18.id(), BigDecimal.ONE, null, null)))).sellerId())
                .isEqualTo(survivor);

        assertThatThrownBy(() -> purchaseService.mergeSellers(owner, survivor, survivor))
                .isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> purchaseService.mergeSellers(owner, survivor, duplicate))
                .isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> purchaseService.mergeSellers(owner, survivor, Ids.next()))
                .isInstanceOf(co.posgomez.application.NotFoundException.class);
        Scope admin = new Scope(Ids.next(), Role.ADMIN, Optional.of(branch.id()));
        assertThatThrownBy(() -> purchaseService.mergeSellers(admin, survivor, duplicate))
                .isInstanceOf(PermissionDeniedException.class);

        // A station that was offline uploads a purchase for the duplicate: it goes to the survivor.
        PurchaseLine line = typo.lines().getFirst();
        Purchase late = Purchase.create(Ids.next(), "C1-999999", typo.branchId(), null, typo.shiftId(), duplicate,
                List.of(PurchaseLine.create("Oro", line.karatId(), line.karatCode(), line.purity(), line.grossGrams(),
                        null, line.ratePricePerGram(), null)),
                co.posgomez.domain.gold.Rounding.NONE, false, owner.userId(), clock.instant());
        StationUpload.Apply apply = new StationUpload.Apply(shiftStore, sellers, purchases, cash, ledger, lots, null);
        apply.store(new StationUpload(null, null, List.of(late), null, null, null), Ids.next());
        assertThat(purchases.byId(late.id()).orElseThrow().sellerId()).isEqualTo(survivor);
        // The old version of a moved purchase, uploaded again, does not undo the move.
        apply.store(new StationUpload(null, null, List.of(typo), null, null, null), Ids.next());
        assertThat(purchases.byId(typo.id()).orElseThrow().sellerId()).isEqualTo(survivor);
        // A station that receives the merge moves its own copy of the purchase.
        PurchaseFakes.Purchases station = new PurchaseFakes.Purchases();
        station.save(typo);
        PurchaseFakes.Sellers stationSellers = new PurchaseFakes.Sellers();
        new StationUpload.Apply(shiftStore, stationSellers, station, cash, ledger, lots, null).store(new StationUpload(
                null, List.of(sellers.byId(survivor).orElseThrow(), sellers.byId(duplicate).orElseThrow()),
                List.of(purchases.byId(typo.id()).orElseThrow()), null, null, null), null);
        assertThat(station.byId(typo.id()).orElseThrow().sellerId()).isEqualTo(survivor);
    }

    @Test
    void yearlyNumberingRestartsEveryYearWithoutRepeatingNumbers() {
        assertThat(buyFrom("1020304050", "Ana").number()).isEqualTo("C1-000001");
        Settings current = settings.get();
        settings.update(owner, new Settings(current.rateRounding(), current.totalRounding(), current.buyMargin(),
                current.maxRateAge(), current.maxAdjustment(), current.smeltingLossTolerance(), current.company(),
                current.receiptFormat(), current.weightDecimals(), current.weights(), true, clock.instant()));
        // The test clock is 2026-12-01 in Colombia.
        assertThat(numbering.status(owner, null).series()).isEqualTo("C1-2026");
        assertThat(buyFrom("1020304050", "Ana").number()).isEqualTo("C1-2026-000001");
        numbering.setNextPurchaseNumber(owner, null, 50);
        assertThat(buyFrom("1020304050", "Ana").number()).isEqualTo("C1-2026-000050");
        numbers.setLast("C1-2026", 3);
        assertThat(numbering.repair(owner, null).nextPurchase()).isEqualTo(51);
        // New year in Colombia: back to 1.
        clock.advance(java.time.Duration.ofDays(31));
        assertThat(buyFrom("1020304050", "Ana").number()).isEqualTo("C1-2027-000001");
        assertThat(numbering.status(owner, null).yearly()).isTrue();
    }
}
