package co.posgomez.application.dashboard;

import co.posgomez.application.Fakes;
import co.posgomez.application.PurchaseFakes;
import co.posgomez.application.cash.ShiftService;
import co.posgomez.application.gold.RateService;
import co.posgomez.application.gold.SettingsService;
import co.posgomez.application.purchase.PurchaseService;
import co.posgomez.application.security.AuditLog;
import co.posgomez.application.smelting.SmeltingService;
import co.posgomez.domain.common.Ids;
import co.posgomez.domain.common.Money;
import co.posgomez.domain.gold.Karat;
import co.posgomez.domain.purchase.Purchase;
import co.posgomez.domain.purchase.Seller;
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

class DashboardServiceTest {

    final Fakes.TestClock clock = new Fakes.TestClock();
    final UUID branch = Ids.next();
    final Fakes.Karats karats = new Fakes.Karats();
    final Fakes.BuyRates rates = new Fakes.BuyRates();
    final AuditLog audit = new AuditLog(new Fakes.Audit(), clock);
    final SettingsService settings = new SettingsService(new Fakes.SettingsStore(), audit, clock);
    final RateService rateService = new RateService(karats, new Fakes.Quotes(), rates, settings, audit, clock);
    final PurchaseFakes.Purchases purchases = new PurchaseFakes.Purchases();
    final PurchaseFakes.Ledger ledger = new PurchaseFakes.Ledger();
    final PurchaseFakes.Shifts shiftStore = new PurchaseFakes.Shifts();
    final PurchaseFakes.Cash cash = new PurchaseFakes.Cash();
    final PurchaseFakes.Lots lots = new PurchaseFakes.Lots();
    final PurchaseFakes.Numbers numbers = new PurchaseFakes.Numbers();
    final PurchaseFakes.Changes changes = new PurchaseFakes.Changes();
    final PurchaseFakes.FixedPoint point = new PurchaseFakes.FixedPoint(branch, null, "WEB");
    final ShiftService shifts = new ShiftService(shiftStore, cash, point, audit, changes, clock);
    final PurchaseService purchaseService = new PurchaseService(new PurchaseFakes.Sellers(), purchases, cash, ledger,
            numbers, karats, rates, settings, shifts, point, audit, changes, clock);
    final SmeltingService smelting = new SmeltingService(lots, purchases, ledger, numbers, settings, point, audit, changes,
            clock);
    final DashboardService dashboard = new DashboardService(purchases, ledger, shiftStore, cash, lots, karats, settings,
            clock);

    final Scope owner = new Scope(Ids.next(), Role.OWNER, Optional.empty());
    final Scope admin = new Scope(Ids.next(), Role.ADMIN, Optional.of(branch));

    Purchase buy(Karat karat, String grams) {
        return purchaseService.register(admin, new PurchaseService.Request(UUID.randomUUID(), null,
                new PurchaseService.SellerData(null, Seller.DocumentType.CC, "123456", "Ana", null, true),
                List.of(new PurchaseService.LineData("Pieza", karat.id(), new BigDecimal(grams), null, null))));
    }

    @Test
    void todayVaultCashAndLastLot() {
        Karat k18 = rateService.createKarat(owner, "18K", "Oro 18 kilates", 750, 4);
        Karat k24 = rateService.createKarat(owner, "24K", "Oro 24 kilates", 999, 1);
        rateService.setManual(owner, k18.id(), Money.cop("263700"), null);
        rateService.setManual(owner, k24.id(), Money.cop("350000"), null);
        shifts.open(admin, null, Money.cop("9000000"));
        Purchase ring = buy(k18, "4.9");
        buy(k24, "2");
        Purchase voided = buy(k18, "1");
        purchaseService.voidPurchase(owner, voided.id(), "Error");

        DashboardService.Dashboard today = dashboard.get(admin, null, null);
        // The test clock is 2026-12-01T15:00Z = 10:00 in Colombia.
        assertThat(today.day()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(today.branchId()).isEqualTo(branch);
        assertThat(today.purchases().count()).isEqualTo(2);
        assertThat(today.purchases().voided()).isEqualTo(1);
        assertThat(today.purchases().netGrams()).isEqualByComparingTo("6.900");
        // 4.9 × 0.750 + 2 × 0.999 = 3.675 + 1.998.
        assertThat(today.purchases().fineGrams()).isEqualByComparingTo("5.673");
        assertThat(today.purchases().paid()).isEqualTo(Money.cop("1992100"));
        assertThat(today.vault()).extracting(DashboardService.VaultLine::karatCode).containsExactly("24K", "18K");
        assertThat(today.cash().openShifts()).isEqualTo(1);
        assertThat(today.cash().expectedCash()).isEqualTo(Money.cop("7007900"));
        assertThat(today.lastLot()).isNull();

        smelting.create(admin, null, List.of(ring.lines().getFirst().id()), null);
        assertThat(dashboard.get(owner, null, null).lastLot().number()).isEqualTo("WEB-L000001");
        assertThat(dashboard.get(owner, null, null).vault()).extracting(DashboardService.VaultLine::karatCode)
                .containsExactly("24K");

        // The next day nothing was bought yet.
        clock.advance(Duration.ofDays(1));
        assertThat(dashboard.get(owner, branch, null).purchases().count()).isZero();
        assertThat(dashboard.get(owner, branch, LocalDate.of(2026, 12, 1)).purchases().count()).isEqualTo(2);

        // An admin of another branch always sees their own branch, whatever they ask for.
        UUID otherBranch = Ids.next();
        Scope other = new Scope(Ids.next(), Role.ADMIN, Optional.of(otherBranch));
        DashboardService.Dashboard theirs = dashboard.get(other, branch, LocalDate.of(2026, 12, 1));
        assertThat(theirs.branchId()).isEqualTo(otherBranch);
        assertThat(theirs.purchases().count()).isZero();
    }
}
