package co.posgomez.application.report;

import co.posgomez.application.dashboard.DashboardService;
import co.posgomez.application.purchase.PurchasePorts;
import co.posgomez.application.security.SecurityPorts;
import co.posgomez.application.smelting.SmeltingService;
import co.posgomez.domain.cash.Shift;
import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.common.Money;
import co.posgomez.domain.purchase.Purchase;
import co.posgomez.domain.purchase.PurchaseLine;
import co.posgomez.domain.purchase.Seller;
import co.posgomez.domain.security.Branch;
import co.posgomez.domain.security.Permission;
import co.posgomez.domain.security.Scope;
import co.posgomez.domain.smelting.SmeltingLot;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Reports for a range of days (Colombian time): purchased gold line by line, totals per karat and gold type,
 * cash shifts with their cash count and crucible lots with their loss and profit. The same data feeds the JSON
 * summary and the Excel export.
 */
public class ReportService {

    /** Longest range in one report, to keep it fast on the station. */
    public static final int MAX_DAYS = 366;

    private final PurchasePorts.PurchaseRepository purchases;
    private final PurchasePorts.SellerRepository sellers;
    private final PurchasePorts.ShiftRepository shifts;
    private final PurchasePorts.CashMovementRepository cash;
    private final SmeltingService.SmeltingRepository lots;
    private final SecurityPorts.BranchRepository branches;

    public ReportService(PurchasePorts.PurchaseRepository purchases, PurchasePorts.SellerRepository sellers,
                         PurchasePorts.ShiftRepository shifts, PurchasePorts.CashMovementRepository cash,
                         SmeltingService.SmeltingRepository lots, SecurityPorts.BranchRepository branches) {
        this.purchases = purchases;
        this.sellers = sellers;
        this.shifts = shifts;
        this.cash = cash;
        this.lots = lots;
        this.branches = branches;
    }

    /** One purchased item, with the data of its purchase, for the detail sheet. */
    public record PurchaseRow(Instant createdAt, String number, String branch, Purchase.Status status, String seller,
                              String sellerDocument, PurchaseLine line, Money purchasePaid) {
    }

    /** Confirmed purchases only. */
    public record KaratTotal(String karatCode, PurchaseLine.GoldType goldType, int lines, BigDecimal netGrams,
                             BigDecimal fineGrams, Money value) {
    }

    public record Totals(int purchases, int voided, BigDecimal netGrams, BigDecimal fineGrams, Money paid) {
    }

    public record ShiftRow(Shift shift, String branch, Money expectedCash) {
    }

    public record LotRow(SmeltingLot lot, String branch) {
    }

    /** @param branchId null when the owner reports every branch together */
    public record Report(LocalDate from, LocalDate to, UUID branchId, List<PurchaseRow> purchases,
                         List<KaratTotal> karatTotals, Totals totals, List<ShiftRow> shifts, List<LotRow> lots) {
    }

    /**
     * @param from     first day included
     * @param to       last day included
     * @param branchId only for the owner: null for every branch
     */
    public Report build(Scope who, LocalDate from, LocalDate to, UUID branchId) {
        who.require(Permission.VIEW_REPORTS);
        if (from == null || to == null || to.isBefore(from)) {
            throw new BusinessRuleException("Indica un rango de fechas válido: la fecha final no puede ser anterior a la inicial");
        }
        if (ChronoUnit.DAYS.between(from, to) >= MAX_DAYS) {
            throw new BusinessRuleException("El reporte puede abarcar hasta " + MAX_DAYS + " días");
        }
        UUID branch = who.allBranches() ? branchId : who.branchId().orElseThrow();
        if (branch != null) {
            who.requireBranch(branch);
        }
        Instant start = from.atStartOfDay(DashboardService.COLOMBIA).toInstant();
        Instant end = to.plusDays(1).atStartOfDay(DashboardService.COLOMBIA).toInstant();
        Map<UUID, String> branchNames = branches.all().stream().collect(Collectors.toMap(Branch::id, Branch::name));
        Function<UUID, String> name = id -> branchNames.getOrDefault(id, "?");

        List<Purchase> found = purchases.between(branch, start, end).stream()
                .sorted(Comparator.comparing(Purchase::createdAt)).toList();
        Map<UUID, Seller> sellerCache = new HashMap<>();
        List<PurchaseRow> rows = found.stream().flatMap(p -> {
            Seller s = sellerCache.computeIfAbsent(p.sellerId(), id -> sellers.byId(id).orElse(null));
            return p.lines().stream().map(l -> new PurchaseRow(p.createdAt(), p.number(), name.apply(p.branchId()),
                    p.status(), s == null ? "?" : s.name(), s == null ? "" : s.documentType() + " " + s.documentNumber(),
                    l, p.paid()));
        }).toList();

        List<Purchase> confirmed = found.stream().filter(p -> p.status() == Purchase.Status.CONFIRMED).toList();
        Map<String, List<PurchaseLine>> byKaratAndType = new LinkedHashMap<>();
        confirmed.stream().flatMap(p -> p.lines().stream())
                .sorted(Comparator.comparing(PurchaseLine::karatCode).thenComparing(PurchaseLine::goldType))
                .forEach(l -> byKaratAndType.computeIfAbsent(l.karatCode() + "|" + l.goldType(), k -> new java.util.ArrayList<>())
                        .add(l));
        List<KaratTotal> karatTotals = byKaratAndType.values().stream().map(ls -> new KaratTotal(ls.getFirst().karatCode(),
                ls.getFirst().goldType(), ls.size(), sum(ls, l -> l.netGrams().value()), sum(ls, l -> l.fineGrams().value()),
                ls.stream().map(PurchaseLine::value).reduce(Money.ZERO, Money::plus))).toList();
        List<PurchaseLine> confirmedLines = confirmed.stream().flatMap(p -> p.lines().stream()).toList();
        Totals totals = new Totals(confirmed.size(), found.size() - confirmed.size(),
                sum(confirmedLines, l -> l.netGrams().value()), sum(confirmedLines, l -> l.fineGrams().value()),
                confirmed.stream().map(Purchase::paid).reduce(Money.ZERO, Money::plus));

        List<ShiftRow> shiftRows = shifts.between(branch, start, end).stream()
                .sorted(Comparator.comparing(Shift::openedAt))
                .map(s -> new ShiftRow(s, name.apply(s.branchId()), s.isOpen()
                        ? co.posgomez.domain.cash.CashMovement.expectedCash(s, cash.byShift(s.id())) : s.expectedCash()))
                .toList();
        List<LotRow> lotRows = lots.between(branch, start, end).stream()
                .sorted(Comparator.comparing(SmeltingLot::createdAt))
                .map(l -> new LotRow(l, name.apply(l.branchId()))).toList();
        return new Report(from, to, branch, rows, karatTotals, totals, shiftRows, lotRows);
    }

    private static <T> BigDecimal sum(List<T> items, Function<T, BigDecimal> value) {
        return items.stream().map(value).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
