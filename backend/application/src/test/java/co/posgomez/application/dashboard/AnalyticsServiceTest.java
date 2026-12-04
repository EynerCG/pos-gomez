package co.posgomez.application.dashboard;

import co.posgomez.application.Fakes;
import co.posgomez.application.PurchaseFakes;
import co.posgomez.application.cash.ShiftService;
import co.posgomez.application.gold.RateService;
import co.posgomez.application.gold.SettingsService;
import co.posgomez.application.purchase.PurchaseService;
import co.posgomez.application.security.AuditLog;
import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.common.Grams;
import co.posgomez.domain.common.Ids;
import co.posgomez.domain.common.Money;
import co.posgomez.domain.common.Purity;
import co.posgomez.domain.gold.Karat;
import co.posgomez.domain.gold.ReferenceQuote;
import co.posgomez.domain.purchase.Seller;
import co.posgomez.domain.security.Branch;
import co.posgomez.domain.security.Role;
import co.posgomez.domain.security.Scope;
import co.posgomez.domain.security.User;
import co.posgomez.domain.smelting.SmeltingLot;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AnalyticsServiceTest {

    final Fakes.TestClock clock = new Fakes.TestClock();
    final Branch center = new Branch(Ids.next(), "Centro", "", true);
    final UUID branch = center.id();
    final Fakes.Karats karats = new Fakes.Karats();
    final Fakes.BuyRates rates = new Fakes.BuyRates();
    final Fakes.Quotes quotes = new Fakes.Quotes();
    final Fakes.Branches branches = new Fakes.Branches();
    final AuditLog audit = new AuditLog(new Fakes.Audit(), clock);
    final SettingsService settings = new SettingsService(new Fakes.SettingsStore(), audit, clock);
    final RateService rateService = new RateService(karats, quotes, rates, settings, audit, clock);
    final PurchaseFakes.Sellers sellers = new PurchaseFakes.Sellers();
    final PurchaseFakes.Purchases purchases = new PurchaseFakes.Purchases();
    final PurchaseFakes.Ledger ledger = new PurchaseFakes.Ledger();
    final PurchaseFakes.Shifts shiftStore = new PurchaseFakes.Shifts();
    final PurchaseFakes.Cash cash = new PurchaseFakes.Cash();
    final PurchaseFakes.Lots lots = new PurchaseFakes.Lots();
    final Fakes.Users users = new Fakes.Users();
    final PurchaseFakes.Numbers numbers = new PurchaseFakes.Numbers();
    final PurchaseFakes.Changes changes = new PurchaseFakes.Changes();
    final PurchaseFakes.FixedPoint point = new PurchaseFakes.FixedPoint(branch, null, "WEB");
    final ShiftService shifts = new ShiftService(shiftStore, cash, point, audit, changes, clock);
    final PurchaseService purchaseService = new PurchaseService(sellers, purchases, cash, ledger, numbers, karats, rates,
            settings, shifts, point, audit, changes, clock);
    final AnalyticsService analytics = new AnalyticsService(purchases, sellers, shiftStore, cash, lots, quotes, branches,
            users, settings, clock);

    final Scope owner = new Scope(Ids.next(), Role.OWNER, Optional.empty());
    final Scope admin = new Scope(Ids.next(), Role.ADMIN, Optional.of(branch));

    void buy(Karat karat, String grams, String document, String name) {
        purchaseService.register(admin, new PurchaseService.Request(UUID.randomUUID(), null,
                new PurchaseService.SellerData(null, Seller.DocumentType.CC, document, name, null, true),
                List.of(new PurchaseService.LineData("Pieza", karat.id(), new BigDecimal(grams), null, null))));
    }

    @Test
    void marginAgainstTheMarketSellersAndThePreviousRange() {
        branches.save(center);
        Karat k18 = rateService.createKarat(owner, "18K", "Oro 18 kilates", 750, 4);
        Karat k24 = rateService.createKarat(owner, "24K", "Oro 24 kilates", 999, 1);
        rateService.setManual(owner, k18.id(), Money.cop("263700"), null);
        rateService.setManual(owner, k24.id(), Money.cop("350000"), null);
        quotes.save(ReferenceQuote.direct(Money.cop("400000"), "Manual", Instant.parse("2026-12-01T14:00:00Z"), null));
        shifts.open(admin, null, Money.cop("9000000"));
        buy(k18, "4.9", "123456", "Ana");
        buy(k24, "2", "123456", "Ana");

        LocalDate dec1 = LocalDate.of(2026, 12, 1);
        AnalyticsService.Analytics day1 = analytics.build(owner, dec1, dec1, null);
        assertThat(day1.previousFrom()).isEqualTo(LocalDate.of(2026, 11, 30));
        assertThat(day1.current().purchases()).isEqualTo(2);
        assertThat(day1.current().paid()).isEqualByComparingTo("1992100");
        assertThat(day1.current().fineGrams()).isEqualByComparingTo("5.673");
        // 5.673 fine grams × 400.000 = 2.269.200; paid 1.992.100 → 277.100 (12,21 %).
        assertThat(day1.current().marketValue()).isEqualByComparingTo("2269200");
        assertThat(day1.current().margin()).isEqualByComparingTo("277100");
        assertThat(day1.current().marginPercent()).isEqualByComparingTo("12.21");
        assertThat(day1.current().sellers()).isEqualTo(1);
        assertThat(day1.current().newSellers()).isEqualTo(1);
        assertThat(day1.previous().purchases()).isZero();
        assertThat(day1.daily()).singleElement().satisfies(d -> assertThat(d.marketPrice()).isEqualByComparingTo("400000"));
        assertThat(day1.karats()).extracting(AnalyticsService.KaratMix::karatCode).containsExactly("18K", "24K");
        // 2026-12-01 is a Tuesday; the test clock is 10:00 in Colombia.
        assertThat(day1.hours()).singleElement().satisfies(h -> {
            assertThat(h.weekday()).isEqualTo(2);
            assertThat(h.hour()).isEqualTo(10);
            assertThat(h.purchases()).isEqualTo(2);
        });
        assertThat(day1.topSellers()).singleElement().satisfies(s -> {
            assertThat(s.name()).isEqualTo("Ana");
            assertThat(s.isNew()).isTrue();
        });
        assertThat(day1.vault().getFirst().items()).isEqualTo(2);
        assertThat(day1.cash().openShifts()).isEqualTo(1);
        assertThat(day1.branches()).singleElement().satisfies(b -> assertThat(b.branch()).isEqualTo("Centro"));

        // Ana comes back the next day: she is a returning seller, and the previous range is the first day.
        clock.advance(Duration.ofDays(1));
        buy(k18, "1", "123456", "Ana");
        buy(k18, "1", "999", "Beto");
        LocalDate dec2 = LocalDate.of(2026, 12, 2);
        AnalyticsService.Analytics day2 = analytics.build(admin, dec2, dec2, null);
        assertThat(day2.current().sellers()).isEqualTo(2);
        assertThat(day2.current().returningSellers()).isEqualTo(1);
        assertThat(day2.current().newSellers()).isEqualTo(1);
        assertThat(day2.previous().purchases()).isEqualTo(2);
        assertThat(day2.topSellers()).filteredOn(AnalyticsService.TopSeller::isNew)
                .extracting(AnalyticsService.TopSeller::name).containsExactly("Beto");
    }

    @Test
    void lotsThatLostMoreThanTheToleranceComeWithTheirDetail() {
        branches.save(center);
        User maker = new User(Ids.next(), "ana", "Ana Dueña", "x", Role.OWNER, null, true, 0, null, clock.instant());
        users.save(maker);
        SmeltingLot.Input input = new SmeltingLot.Input(Ids.next(), Ids.next(), Ids.next(), new Purity(750),
                Grams.of("10"), Grams.of("7.5"), Money.cop("2000000"));
        SmeltingLot lot = SmeltingLot.create("F-1", branch, null, List.of(input), "", maker.id(), clock.instant())
                .smelted(Grams.of("9.5"), clock.instant());
        lots.save(lot);

        LocalDate day = LocalDate.ofInstant(clock.instant(), java.time.ZoneId.of("America/Bogota"));
        AnalyticsService.Smelting smelting = analytics.build(owner, day, day, null).smelting();

        assertThat(smelting.lossAboveTolerance()).isEqualTo(1);
        // 0,5 g of 10 g = 5 %; 5 % of what the lot cost (2.000.000) = 100.000.
        assertThat(smelting.lossLots()).singleElement().satisfies(l -> {
            assertThat(l.number()).isEqualTo("F-1");
            assertThat(l.lossPercent()).isEqualByComparingTo("5");
            assertThat(l.lossGrams()).isEqualByComparingTo("0.5");
            assertThat(l.estimatedLoss()).isEqualByComparingTo("100000");
            assertThat(l.createdBy()).isEqualTo("Ana Dueña");
            assertThat(l.smeltedAt()).isEqualTo(clock.instant());
        });
    }

    @Test
    void capitalInTheSmeltingCountsUnsoldLotsOfAnyDate() {
        branches.save(center);
        SmeltingLot.Input input = new SmeltingLot.Input(Ids.next(), Ids.next(), Ids.next(), new Purity(750),
                Grams.of("10"), Grams.of("7.5"), Money.cop("2000000"));
        SmeltingLot.Input other = new SmeltingLot.Input(Ids.next(), Ids.next(), Ids.next(), new Purity(750),
                Grams.of("4"), Grams.of("3"), Money.cop("800000"));
        // Made long before the range and still in the crucible: it is capital all the same.
        lots.save(SmeltingLot.create("F-1", branch, null, List.of(input), "", null,
                clock.instant().minus(java.time.Duration.ofDays(60))));
        SmeltingLot cancelled = SmeltingLot.create("F-2", branch, null, List.of(other), "", null, clock.instant())
                .cancelled("Error", null, clock.instant());
        lots.save(cancelled);

        LocalDate day = LocalDate.ofInstant(clock.instant(), java.time.ZoneId.of("America/Bogota"));
        AnalyticsService.InProcess inProcess = analytics.build(owner, day, day, null).inProcess();

        assertThat(inProcess.lots()).isEqualTo(1);
        assertThat(inProcess.fineGrams()).isEqualByComparingTo("7.5");
        assertThat(inProcess.cost()).isEqualByComparingTo("2000000");
    }

    @Test
    void rejectsAnInvertedRange() {
        assertThatThrownBy(() -> analytics.build(owner, LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 1), null))
                .isInstanceOf(BusinessRuleException.class);
    }
}
