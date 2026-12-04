package co.posgomez.application.report;

import co.posgomez.application.Fakes;
import co.posgomez.application.PurchaseFakes;
import co.posgomez.application.cash.ShiftService;
import co.posgomez.application.gold.RateService;
import co.posgomez.application.gold.SettingsService;
import co.posgomez.application.purchase.PurchaseService;
import co.posgomez.application.security.AuditLog;
import co.posgomez.application.smelting.SmeltingService;
import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.common.Ids;
import co.posgomez.domain.common.Money;
import co.posgomez.domain.gold.Karat;
import co.posgomez.domain.purchase.Purchase;
import co.posgomez.domain.purchase.PurchaseLine;
import co.posgomez.domain.purchase.Seller;
import co.posgomez.domain.security.Branch;
import co.posgomez.domain.security.Role;
import co.posgomez.domain.security.Scope;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReportServiceTest {

    final Fakes.TestClock clock = new Fakes.TestClock();
    final Fakes.Branches branches = new Fakes.Branches();
    final Branch center = new Branch(Ids.next(), "Centro", "Calle 1", true);
    final UUID branch = center.id();
    final Fakes.Karats karats = new Fakes.Karats();
    final Fakes.BuyRates rates = new Fakes.BuyRates();
    final AuditLog audit = new AuditLog(new Fakes.Audit(), clock);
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
    final PurchaseFakes.FixedPoint point = new PurchaseFakes.FixedPoint(branch, null, "WEB");
    final ShiftService shifts = new ShiftService(shiftStore, cash, point, audit, changes, clock);
    final PurchaseService purchaseService = new PurchaseService(sellers, purchases, cash, ledger, numbers, karats, rates,
            settings, shifts, point, audit, changes, clock);
    final SmeltingService smelting = new SmeltingService(lots, purchases, ledger, numbers, settings, point, audit, changes,
            clock);
    final ReportService reports = new ReportService(purchases, sellers, shiftStore, cash, lots, branches);

    final Scope owner = new Scope(Ids.next(), Role.OWNER, Optional.empty());
    final Scope admin = new Scope(Ids.next(), Role.ADMIN, Optional.of(branch));
    final LocalDate day = LocalDate.of(2026, 12, 1);

    Purchase buy(Karat karat, String grams, PurchaseLine.GoldType type, Integer pieces) {
        return purchaseService.register(admin, new PurchaseService.Request(UUID.randomUUID(), null,
                new PurchaseService.SellerData(null, Seller.DocumentType.CC, "123456", "Ana", null, true),
                List.of(new PurchaseService.LineData("Pieza", karat.id(), new BigDecimal(grams), null, null, type,
                        pieces))));
    }

    @Test
    void purchasesTotalsShiftsAndLotsOfTheRange() {
        branches.save(center);
        Karat k18 = rateService.createKarat(owner, "18K", "Oro 18 kilates", 750, 4);
        Karat k24 = rateService.createKarat(owner, "24K", "Oro 24 kilates", 999, 1);
        rateService.setManual(owner, k18.id(), Money.cop("263700"), null);
        rateService.setManual(owner, k24.id(), Money.cop("350000"), null);
        shifts.open(admin, null, Money.cop("9000000"));
        Purchase loose = buy(k18, "4.9", PurchaseLine.GoldType.LOOSE, null);
        buy(k18, "3", PurchaseLine.GoldType.SMELTED, 2);
        buy(k24, "2", PurchaseLine.GoldType.SMELTED, null);
        Purchase voided = buy(k18, "1", PurchaseLine.GoldType.LOOSE, null);
        purchaseService.voidPurchase(owner, voided.id(), "Error");
        smelting.create(admin, null, List.of(loose.lines().getFirst().id()), null);

        ReportService.Report report = reports.build(admin, day, day, null);
        assertThat(report.branchId()).isEqualTo(branch);
        // Voided purchases are listed but do not add up.
        assertThat(report.purchases()).hasSize(4);
        assertThat(report.purchases().getFirst().branch()).isEqualTo("Centro");
        assertThat(report.purchases().getFirst().seller()).isEqualTo("Ana");
        assertThat(report.purchases().getFirst().sellerDocument()).isEqualTo("CC 123456");
        assertThat(report.totals().purchases()).isEqualTo(3);
        assertThat(report.totals().voided()).isEqualTo(1);
        assertThat(report.totals().netGrams()).isEqualByComparingTo("9.900");
        // 7.9 × 0.750 + 2 × 0.999 = 5.925 + 1.998.
        assertThat(report.totals().fineGrams()).isEqualByComparingTo("7.923");
        assertThat(report.karatTotals()).extracting(ReportService.KaratTotal::karatCode, ReportService.KaratTotal::goldType)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("18K", PurchaseLine.GoldType.LOOSE),
                        org.assertj.core.groups.Tuple.tuple("18K", PurchaseLine.GoldType.SMELTED),
                        org.assertj.core.groups.Tuple.tuple("24K", PurchaseLine.GoldType.SMELTED));
        assertThat(report.shifts()).hasSize(1);
        // Open shift: expected cash is calculated on the fly.
        assertThat(report.shifts().getFirst().expectedCash().amount())
                .isEqualByComparingTo(new BigDecimal("9000000").subtract(report.totals().paid().amount()));
        assertThat(report.lots()).extracting(l -> l.lot().number()).containsExactly("WEB-L000001");

        // The owner sees every branch; the next day is empty.
        assertThat(reports.build(owner, day, day, null).purchases()).hasSize(4);
        clock.advance(Duration.ofDays(1));
        assertThat(reports.build(owner, day.plusDays(1), day.plusDays(1), branch).purchases()).isEmpty();
        // An admin of another branch only sees their own branch.
        Scope other = new Scope(Ids.next(), Role.ADMIN, Optional.of(Ids.next()));
        assertThat(reports.build(other, day, day, branch).purchases()).isEmpty();
    }

    @Test
    void validatesTheRange() {
        assertThatThrownBy(() -> reports.build(owner, day, day.minusDays(1), null))
                .isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> reports.build(owner, null, day, null)).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> reports.build(owner, day, day.plusDays(ReportService.MAX_DAYS), null))
                .isInstanceOf(BusinessRuleException.class);
        assertThat(reports.build(owner, day, day.plusDays(ReportService.MAX_DAYS - 1), null).purchases()).isEmpty();
    }
}
