package co.posgomez.application.dashboard;

import co.posgomez.application.gold.GoldPorts;
import co.posgomez.application.gold.SettingsService;
import co.posgomez.application.purchase.PurchasePorts;
import co.posgomez.application.smelting.SmeltingService;
import co.posgomez.domain.cash.CashMovement;
import co.posgomez.domain.cash.Shift;
import co.posgomez.domain.common.Money;
import co.posgomez.domain.gold.Karat;
import co.posgomez.domain.purchase.Purchase;
import co.posgomez.domain.purchase.PurchaseLine;
import co.posgomez.domain.security.Permission;
import co.posgomez.domain.security.Scope;
import co.posgomez.domain.smelting.SmeltingLot;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Basic dashboard (milestone 9): gold bought on a day, gold in the vault per karat, cash in the open shifts
 * and the last crucible lot. The owner sees every branch together or one; an admin only theirs.
 */
public class DashboardService {

    /** Days are counted in Colombian time. */
    public static final ZoneId COLOMBIA = ZoneId.of("America/Bogota");

    private final PurchasePorts.PurchaseRepository purchases;
    private final PurchasePorts.LedgerRepository ledger;
    private final PurchasePorts.ShiftRepository shifts;
    private final PurchasePorts.CashMovementRepository cash;
    private final SmeltingService.SmeltingRepository lots;
    private final GoldPorts.KaratRepository karats;
    private final SettingsService settings;
    private final Clock clock;

    public DashboardService(PurchasePorts.PurchaseRepository purchases, PurchasePorts.LedgerRepository ledger,
                            PurchasePorts.ShiftRepository shifts, PurchasePorts.CashMovementRepository cash,
                            SmeltingService.SmeltingRepository lots, GoldPorts.KaratRepository karats,
                            SettingsService settings, Clock clock) {
        this.purchases = purchases;
        this.ledger = ledger;
        this.shifts = shifts;
        this.cash = cash;
        this.lots = lots;
        this.karats = karats;
        this.settings = settings;
        this.clock = clock;
    }

    /** Confirmed purchases of the day; voided ones are counted apart. */
    public record DayPurchases(int count, int voided, BigDecimal netGrams, BigDecimal fineGrams, Money paid) {
    }

    public record VaultLine(UUID karatId, String karatCode, BigDecimal grams, BigDecimal fineGrams) {
    }

    public record Cash(int openShifts, Money expectedCash) {
    }

    public record LastLot(UUID id, String number, SmeltingLot.Status status, BigDecimal lossPercent,
                          boolean lossAboveTolerance, BigDecimal profit) {
    }

    /** @param branchId null when the owner looks at every branch together */
    public record Dashboard(LocalDate day, UUID branchId, DayPurchases purchases, List<VaultLine> vault, Cash cash,
                            LastLot lastLot) {
    }

    /**
     * @param branchId only for the owner: null for every branch together
     * @param day      null for today (Colombian time)
     */
    public Dashboard get(Scope who, UUID branchId, LocalDate day) {
        who.require(Permission.VIEW_REPORTS);
        UUID branch = who.allBranches() ? branchId : who.branchId().orElseThrow();
        if (branch != null) {
            who.requireBranch(branch);
        }
        LocalDate date = day == null ? LocalDate.now(clock.withZone(COLOMBIA)) : day;
        Instant from = date.atStartOfDay(COLOMBIA).toInstant();
        Instant to = date.plusDays(1).atStartOfDay(COLOMBIA).toInstant();
        return new Dashboard(date, branch, dayPurchases(branch, from, to), vault(branch), cash(branch), lastLot(branch));
    }

    private DayPurchases dayPurchases(UUID branch, Instant from, Instant to) {
        List<Purchase> all = purchases.between(branch, from, to);
        List<Purchase> confirmed = all.stream().filter(p -> p.status() == Purchase.Status.CONFIRMED).toList();
        List<PurchaseLine> lines = confirmed.stream().flatMap(p -> p.lines().stream()).toList();
        return new DayPurchases(confirmed.size(), all.size() - confirmed.size(),
                lines.stream().map(l -> l.netGrams().value()).reduce(BigDecimal.ZERO, BigDecimal::add),
                lines.stream().map(l -> l.fineGrams().value()).reduce(BigDecimal.ZERO, BigDecimal::add),
                confirmed.stream().map(Purchase::paid).reduce(Money.ZERO, Money::plus));
    }

    /** Adds up the branches when the owner looks at all of them; karats with nothing in the vault are left out. */
    private List<VaultLine> vault(UUID branch) {
        Map<UUID, Karat> byId = karats.all().stream().collect(Collectors.toMap(Karat::id, Function.identity()));
        Map<UUID, List<PurchasePorts.Balance>> perKarat = ledger.balances(branch).stream()
                .collect(Collectors.groupingBy(PurchasePorts.Balance::karatId));
        return perKarat.entrySet().stream()
                .map(e -> new VaultLine(e.getKey(), byId.containsKey(e.getKey()) ? byId.get(e.getKey()).code() : "?",
                        e.getValue().stream().map(PurchasePorts.Balance::grams).reduce(BigDecimal.ZERO, BigDecimal::add),
                        e.getValue().stream().map(PurchasePorts.Balance::fineGrams).reduce(BigDecimal.ZERO, BigDecimal::add)))
                .filter(v -> v.grams().signum() != 0)
                .sorted(Comparator.comparingInt(v -> byId.containsKey(v.karatId()) ? byId.get(v.karatId()).sortOrder() : 999))
                .toList();
    }

    private Cash cash(UUID branch) {
        List<Shift> open = shifts.allOpen(branch);
        Money expected = open.stream().map(s -> CashMovement.expectedCash(s, cash.byShift(s.id())))
                .reduce(Money.ZERO, Money::plus);
        return new Cash(open.size(), expected);
    }

    private LastLot lastLot(UUID branch) {
        BigDecimal tolerance = settings.get().smeltingLossTolerance();
        return lots.latest(branch, co.posgomez.application.Page.first(1)).stream().findFirst()
                .map(l -> new LastLot(l.id(), l.number(), l.status(), l.lossPercent(), l.lossAboveTolerance(tolerance),
                        l.profit()))
                .orElse(null);
    }
}
