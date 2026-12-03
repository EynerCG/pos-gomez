package co.posgomez.api.dashboard;

import co.posgomez.application.dashboard.AnalyticsService;
import co.posgomez.application.dashboard.DashboardService;
import co.posgomez.application.gold.GoldPorts;
import co.posgomez.application.gold.SettingsService;
import co.posgomez.application.purchase.PurchasePorts;
import co.posgomez.application.security.SecurityPorts;
import co.posgomez.application.smelting.SmeltingService;
import co.posgomez.domain.security.Scope;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Basic dashboard. The same in the cloud (every branch) and on the station (its branch, with local data). */
@RestController
@RequestMapping("/api/dashboard")
class DashboardController {

    private final DashboardService dashboard;
    private final AnalyticsService analytics;

    DashboardController(DashboardService dashboard, AnalyticsService analytics) {
        this.dashboard = dashboard;
        this.analytics = analytics;
    }

    /**
     * Business analytics for a range of days compared with the previous range of the same length.
     *
     * @param branchId only for the owner; empty to add up every branch
     */
    @GetMapping("/analytics")
    @Transactional(readOnly = true)
    AnalyticsService.Analytics analytics(Scope who,
                                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                         @RequestParam(required = false) UUID branchId) {
        return analytics.build(who, from, to, branchId);
    }

    /**
     * @param branchId only for the owner; empty to add up every branch
     * @param day      ISO date (2026-12-02); empty for today in Colombian time
     */
    @GetMapping
    @Transactional(readOnly = true)
    DashboardView get(Scope who, @RequestParam(required = false) UUID branchId,
                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate day) {
        return DashboardView.of(dashboard.get(who, branchId, day));
    }

    record PurchasesView(int count, int voided, BigDecimal netGrams, BigDecimal fineGrams, BigDecimal paid) {
    }

    record VaultView(UUID karatId, String karatCode, BigDecimal grams, BigDecimal fineGrams) {
    }

    record CashView(int openShifts, BigDecimal expectedCash) {
    }

    record DashboardView(LocalDate day, UUID branchId, PurchasesView purchases, List<VaultView> vault, CashView cash,
                         DashboardService.LastLot lastLot) {
        static DashboardView of(DashboardService.Dashboard d) {
            DashboardService.DayPurchases p = d.purchases();
            return new DashboardView(d.day(), d.branchId(),
                    new PurchasesView(p.count(), p.voided(), p.netGrams(), p.fineGrams(), p.paid().amount()),
                    d.vault().stream().map(v -> new VaultView(v.karatId(), v.karatCode(), v.grams(), v.fineGrams())).toList(),
                    new CashView(d.cash().openShifts(), d.cash().expectedCash().amount()), d.lastLot());
        }
    }

    @Configuration
    static class DashboardUseCases {

        @Bean
        DashboardService dashboardService(PurchasePorts.PurchaseRepository purchases, PurchasePorts.LedgerRepository ledger,
                                          PurchasePorts.ShiftRepository shifts, PurchasePorts.CashMovementRepository cash,
                                          SmeltingService.SmeltingRepository lots, GoldPorts.KaratRepository karats,
                                          SettingsService settings, Clock clock) {
            return new DashboardService(purchases, ledger, shifts, cash, lots, karats, settings, clock);
        }

        @Bean
        AnalyticsService analyticsService(PurchasePorts.PurchaseRepository purchases, PurchasePorts.SellerRepository sellers,
                                          PurchasePorts.ShiftRepository shifts, PurchasePorts.CashMovementRepository cash,
                                          SmeltingService.SmeltingRepository lots, GoldPorts.QuoteRepository quotes,
                                          SecurityPorts.BranchRepository branches, SecurityPorts.UserRepository users,
                                          SettingsService settings, Clock clock) {
            return new AnalyticsService(purchases, sellers, shifts, cash, lots, quotes, branches, users, settings, clock);
        }
    }
}
