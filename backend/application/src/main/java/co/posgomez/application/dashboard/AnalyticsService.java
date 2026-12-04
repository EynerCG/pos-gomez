package co.posgomez.application.dashboard;

import co.posgomez.application.gold.GoldPorts;
import co.posgomez.application.gold.SettingsService;
import co.posgomez.application.purchase.PurchasePorts;
import co.posgomez.application.security.SecurityPorts;
import co.posgomez.application.smelting.SmeltingService;
import co.posgomez.domain.cash.CashMovement;
import co.posgomez.domain.cash.Shift;
import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.gold.ReferenceQuote;
import co.posgomez.domain.purchase.Purchase;
import co.posgomez.domain.purchase.PurchaseLine;
import co.posgomez.domain.purchase.Seller;
import co.posgomez.domain.security.Branch;
import co.posgomez.domain.security.Permission;
import co.posgomez.domain.security.Scope;
import co.posgomez.domain.smelting.SmeltingLot;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Business analytics for a range of days (Colombian time): how much gold was bought and at what margin against the
 * market, compared with the previous range of the same length; daily trend, mix by karat and branch, when the sellers
 * come, the best sellers and how many are new, the crucible results, gold sitting in the vault and cash differences.
 * Read only.
 */
public class AnalyticsService {

    /** Longest range, to keep it fast on the station. */
    public static final int MAX_DAYS = 366;
    /** A seller is "returning" when they sold to the business in this window before the range. */
    static final int RETURNING_WINDOW_DAYS = 365;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final PurchasePorts.PurchaseRepository purchases;
    private final PurchasePorts.SellerRepository sellers;
    private final PurchasePorts.ShiftRepository shifts;
    private final PurchasePorts.CashMovementRepository cash;
    private final SmeltingService.SmeltingRepository lots;
    private final GoldPorts.QuoteRepository quotes;
    private final SecurityPorts.BranchRepository branches;
    private final SecurityPorts.UserRepository users;
    private final SettingsService settings;
    private final Clock clock;

    public AnalyticsService(PurchasePorts.PurchaseRepository purchases, PurchasePorts.SellerRepository sellers,
                            PurchasePorts.ShiftRepository shifts, PurchasePorts.CashMovementRepository cash,
                            SmeltingService.SmeltingRepository lots, GoldPorts.QuoteRepository quotes,
                            SecurityPorts.BranchRepository branches, SecurityPorts.UserRepository users,
                            SettingsService settings, Clock clock) {
        this.purchases = purchases;
        this.sellers = sellers;
        this.shifts = shifts;
        this.cash = cash;
        this.lots = lots;
        this.quotes = quotes;
        this.branches = branches;
        this.users = users;
        this.settings = settings;
        this.clock = clock;
    }

    /**
     * Figures of one range. Market value is the fine gold bought priced at the reference quote in force when it was
     * bought; margin is that value minus what was paid (null when there was no quote).
     */
    public record Kpis(int purchases, int voided, BigDecimal paid, BigDecimal netGrams, BigDecimal fineGrams,
                       BigDecimal averageTicket, BigDecimal paidPerFineGram, BigDecimal marketValue, BigDecimal margin,
                       BigDecimal marginPercent, int sellers, int newSellers, int returningSellers, int adjustedLines,
                       BigDecimal averageAdjustmentPercent, int expiredRatePurchases) {
    }

    /** @param marketPrice last reference price of a fine gram that day; null without quotes */
    public record DayPoint(LocalDate day, int purchases, BigDecimal paid, BigDecimal fineGrams, BigDecimal marketPrice) {
    }

    public record KaratMix(String karatCode, int lines, BigDecimal netGrams, BigDecimal fineGrams, BigDecimal paid,
                           BigDecimal paidPerNetGram, BigDecimal marginPercent) {
    }

    public record TypeMix(PurchaseLine.GoldType goldType, int lines, BigDecimal fineGrams, BigDecimal paid) {
    }

    public record BranchMix(UUID branchId, String branch, int purchases, BigDecimal paid, BigDecimal fineGrams) {
    }

    /** Purchases per weekday (1 Monday … 7 Sunday) and hour (0–23), Colombian time. */
    public record HourCell(int weekday, int hour, int purchases, BigDecimal paid) {
    }

    /** Only the name: documents stay in the reports. */
    public record TopSeller(UUID sellerId, String name, int purchases, BigDecimal paid, BigDecimal fineGrams,
                            Instant lastPurchaseAt, boolean isNew) {
    }

    public record Smelting(int lots, int inCrucible, int smelted, int sold, int cancelled, BigDecimal inputNetGrams,
                           BigDecimal grainGrams, BigDecimal averageLossPercent, int lossAboveTolerance,
                           BigDecimal soldCost, BigDecimal received, BigDecimal profit, BigDecimal profitPercent,
                           List<LossLot> lossLots) {
    }

    /**
     * A lot that lost more than the tolerance in the crucible: what it lost and what that gold cost (cost of the lot
     * times the loss percent), when it was smelted and who created it.
     */
    public record LossLot(UUID lotId, String number, BigDecimal lossPercent, BigDecimal lossGrams,
                          BigDecimal estimatedLoss, Instant smeltedAt, String createdBy) {
    }

    /**
     * Capital in the smelting: lots not yet sold nor cancelled, whatever their date. Fine grams are the assay when
     * there is one, otherwise the estimate (never more than the grain).
     */
    public record InProcess(int lots, BigDecimal fineGrams, BigDecimal cost) {
    }

    /** Gold still in the vault by how long ago it was bought. */
    public record VaultAge(String bucket, int items, BigDecimal fineGrams, BigDecimal cost) {
    }

    public record Cash(int openShifts, BigDecimal expectedCash, int closedShifts, BigDecimal shortages,
                       BigDecimal surpluses) {
    }

    public record Analytics(LocalDate from, LocalDate to, LocalDate previousFrom, LocalDate previousTo, UUID branchId,
                            Kpis current, Kpis previous, List<DayPoint> daily, List<KaratMix> karats,
                            List<TypeMix> goldTypes, List<BranchMix> branches, List<HourCell> hours,
                            List<TopSeller> topSellers, Smelting smelting, InProcess inProcess, List<VaultAge> vault, Cash cash,
                            BigDecimal currentMarketPrice, Instant generatedAt) {
    }

    /**
     * @param from     first day included
     * @param to       last day included
     * @param branchId only for the owner: null for every branch
     */
    public Analytics build(Scope who, LocalDate from, LocalDate to, UUID branchId) {
        who.require(Permission.VIEW_REPORTS);
        if (from == null || to == null || to.isBefore(from)) {
            throw new BusinessRuleException("Indica un rango de fechas válido: la fecha final no puede ser anterior a la inicial");
        }
        long days = ChronoUnit.DAYS.between(from, to) + 1;
        if (days > MAX_DAYS) {
            throw new BusinessRuleException("El tablero puede abarcar hasta " + MAX_DAYS + " días");
        }
        UUID branch = who.allBranches() ? branchId : who.branchId().orElseThrow();
        if (branch != null) {
            who.requireBranch(branch);
        }
        LocalDate prevTo = from.minusDays(1);
        LocalDate prevFrom = prevTo.minusDays(days - 1);
        Instant start = startOf(from);
        Instant end = startOf(to.plusDays(1));
        Instant prevStart = startOf(prevFrom);

        // One read of purchases covers the range, the previous range and the window that tells returning sellers.
        Instant historyStart = prevStart.minus(Duration.ofDays(RETURNING_WINDOW_DAYS));
        List<Purchase> history = purchases.between(branch, historyStart, end);
        List<Purchase> inRange = within(history, start, end);
        List<Purchase> inPrevious = within(history, prevStart, start);
        QuoteBook book = new QuoteBook(quotes.between(prevStart.minus(Duration.ofDays(30)), end));

        Kpis current = kpis(inRange, within(history, start.minus(Duration.ofDays(RETURNING_WINDOW_DAYS)), start), book);
        Kpis previous = kpis(inPrevious,
                within(history, prevStart.minus(Duration.ofDays(RETURNING_WINDOW_DAYS)), prevStart), book);

        List<Purchase> confirmed = confirmed(inRange);
        Set<UUID> earlierSellers = confirmed(within(history, start.minus(Duration.ofDays(RETURNING_WINDOW_DAYS)), start))
                .stream().map(Purchase::sellerId).collect(Collectors.toSet());
        Map<UUID, String> branchNames = branches.all().stream().collect(Collectors.toMap(Branch::id, Branch::name));

        return new Analytics(from, to, prevFrom, prevTo, branch, current, previous, daily(confirmed, from, to, book),
                karats(confirmed, book), goldTypes(confirmed), branchMix(confirmed, branchNames), hours(confirmed),
                topSellers(confirmed, earlierSellers), smelting(lots.between(branch, start, end)),
                inProcess(lots.unsold(branch)), vault(branch, branchNames.keySet()), cash(branch, start, end),
                quotes.latest().map(q -> q.fineGramPrice().amount()).orElse(null), clock.instant());
    }

    // ---------- KPIs ----------

    private Kpis kpis(List<Purchase> all, List<Purchase> before, QuoteBook book) {
        List<Purchase> confirmed = confirmed(all);
        List<PurchaseLine> lines = lines(confirmed);
        BigDecimal paid = paid(confirmed);
        BigDecimal net = sum(lines, l -> l.netGrams().value());
        BigDecimal fine = sum(lines, l -> l.fineGrams().value());
        BigDecimal market = marketValue(confirmed, book);
        BigDecimal margin = market == null ? null : market.subtract(paid);
        Set<UUID> sellerIds = confirmed.stream().map(Purchase::sellerId).collect(Collectors.toSet());
        Set<UUID> earlier = confirmed(before).stream().map(Purchase::sellerId).collect(Collectors.toSet());
        int returning = (int) sellerIds.stream().filter(earlier::contains).count();
        List<PurchaseLine> adjusted = lines.stream()
                .filter(l -> l.pricePerGram().amount().compareTo(l.ratePricePerGram().amount()) != 0).toList();
        return new Kpis(confirmed.size(), all.size() - confirmed.size(), money(paid), grams(net), grams(fine),
                confirmed.isEmpty() ? null : money(divide(paid, BigDecimal.valueOf(confirmed.size()))),
                fine.signum() == 0 ? null : money(divide(paid, fine)),
                market == null ? null : money(market), margin == null ? null : money(margin),
                margin == null || market.signum() == 0 ? null : percent(margin, market),
                sellerIds.size(), sellerIds.size() - returning, returning, adjusted.size(),
                adjusted.isEmpty() ? null
                        : divide(sum(adjusted, PurchaseLine::adjustmentPercent), BigDecimal.valueOf(adjusted.size()))
                        .setScale(2, RoundingMode.HALF_UP),
                (int) confirmed.stream().filter(Purchase::rateExpired).count());
    }

    /** Null when some purchase has no quote to compare with. */
    private static BigDecimal marketValue(List<Purchase> confirmed, QuoteBook book) {
        BigDecimal total = BigDecimal.ZERO;
        for (Purchase p : confirmed) {
            BigDecimal price = book.priceAt(p.createdAt());
            if (price == null) {
                return null;
            }
            total = total.add(sum(p.lines(), l -> l.fineGrams().value()).multiply(price));
        }
        return total;
    }

    // ---------- Breakdowns ----------

    private static List<DayPoint> daily(List<Purchase> confirmed, LocalDate from, LocalDate to, QuoteBook book) {
        Map<LocalDate, List<Purchase>> byDay = confirmed.stream()
                .collect(Collectors.groupingBy(p -> p.createdAt().atZone(DashboardService.COLOMBIA).toLocalDate()));
        List<DayPoint> out = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            List<Purchase> day = byDay.getOrDefault(d, List.of());
            BigDecimal price = book.priceAt(startOf(d.plusDays(1)).minusMillis(1));
            out.add(new DayPoint(d, day.size(), money(paid(day)), grams(sum(lines(day), l -> l.fineGrams().value())),
                    price == null ? null : money(price)));
        }
        return out;
    }

    private static List<KaratMix> karats(List<Purchase> confirmed, QuoteBook book) {
        Map<String, List<PurchaseLine>> byKarat = new TreeMap<>();
        Map<String, BigDecimal> marketByKarat = new HashMap<>();
        Set<String> unpriced = new HashSet<>();
        for (Purchase p : confirmed) {
            BigDecimal price = book.priceAt(p.createdAt());
            for (PurchaseLine l : p.lines()) {
                byKarat.computeIfAbsent(l.karatCode(), k -> new ArrayList<>()).add(l);
                if (price == null) {
                    unpriced.add(l.karatCode());
                } else {
                    marketByKarat.merge(l.karatCode(), l.fineGrams().value().multiply(price), BigDecimal::add);
                }
            }
        }
        return byKarat.entrySet().stream().map(e -> {
            List<PurchaseLine> ls = e.getValue();
            BigDecimal net = sum(ls, l -> l.netGrams().value());
            BigDecimal value = sum(ls, l -> l.value().amount());
            BigDecimal market = unpriced.contains(e.getKey()) ? null : marketByKarat.get(e.getKey());
            return new KaratMix(e.getKey(), ls.size(), grams(net), grams(sum(ls, l -> l.fineGrams().value())),
                    money(value), net.signum() == 0 ? null : money(divide(value, net)),
                    market == null || market.signum() == 0 ? null : percent(market.subtract(value), market));
        }).sorted(Comparator.comparing(KaratMix::fineGrams).reversed()).toList();
    }

    private static List<TypeMix> goldTypes(List<Purchase> confirmed) {
        Map<PurchaseLine.GoldType, List<PurchaseLine>> byType = lines(confirmed).stream()
                .collect(Collectors.groupingBy(PurchaseLine::goldType, LinkedHashMap::new, Collectors.toList()));
        return byType.entrySet().stream().map(e -> new TypeMix(e.getKey(), e.getValue().size(),
                        grams(sum(e.getValue(), l -> l.fineGrams().value())), money(sum(e.getValue(), l -> l.value().amount()))))
                .sorted(Comparator.comparing(TypeMix::paid).reversed()).toList();
    }

    private static List<BranchMix> branchMix(List<Purchase> confirmed, Map<UUID, String> names) {
        return confirmed.stream().collect(Collectors.groupingBy(Purchase::branchId)).entrySet().stream()
                .map(e -> new BranchMix(e.getKey(), names.getOrDefault(e.getKey(), "?"), e.getValue().size(),
                        money(paid(e.getValue())), grams(sum(lines(e.getValue()), l -> l.fineGrams().value()))))
                .sorted(Comparator.comparing(BranchMix::paid).reversed()).toList();
    }

    private static List<HourCell> hours(List<Purchase> confirmed) {
        Map<Integer, List<Purchase>> cells = confirmed.stream().collect(Collectors.groupingBy(p -> {
            ZonedDateTime t = p.createdAt().atZone(DashboardService.COLOMBIA);
            return t.getDayOfWeek().getValue() * 100 + t.getHour();
        }));
        return cells.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .map(e -> new HourCell(e.getKey() / 100, e.getKey() % 100, e.getValue().size(), money(paid(e.getValue()))))
                .toList();
    }

    private List<TopSeller> topSellers(List<Purchase> confirmed, Set<UUID> earlierSellers) {
        return confirmed.stream().collect(Collectors.groupingBy(Purchase::sellerId)).entrySet().stream()
                .sorted(Comparator.comparing((Map.Entry<UUID, List<Purchase>> e) -> paid(e.getValue())).reversed())
                .limit(8)
                .map(e -> {
                    List<Purchase> ps = e.getValue();
                    String name = sellers.byId(e.getKey()).map(Seller::name).orElse("?");
                    return new TopSeller(e.getKey(), name, ps.size(), money(paid(ps)),
                            grams(sum(lines(ps), l -> l.fineGrams().value())),
                            ps.stream().map(Purchase::createdAt).max(Comparator.naturalOrder()).orElse(null),
                            !earlierSellers.contains(e.getKey()));
                }).toList();
    }

    private Smelting smelting(List<SmeltingLot> found) {
        BigDecimal tolerance = settings.get().smeltingLossTolerance();
        List<SmeltingLot> smelted = found.stream().filter(l -> l.grainGrams() != null).toList();
        List<SmeltingLot> sold = found.stream().filter(l -> l.status() == SmeltingLot.Status.SOLD).toList();
        BigDecimal smeltedInput = sum(smelted, l -> l.inputNetGrams().value());
        BigDecimal grain = sum(smelted, l -> l.grainGrams().value());
        BigDecimal soldCost = sum(sold, l -> l.cost().amount());
        BigDecimal received = sum(sold, l -> l.sale().amountReceived().amount());
        BigDecimal profit = received.subtract(soldCost);
        return new Smelting(found.size(), count(found, SmeltingLot.Status.IN_CRUCIBLE),
                count(found, SmeltingLot.Status.SMELTED) + count(found, SmeltingLot.Status.ASSAYED), sold.size(),
                count(found, SmeltingLot.Status.CANCELLED),
                grams(sum(found.stream().filter(l -> l.status() != SmeltingLot.Status.CANCELLED).toList(),
                        l -> l.inputNetGrams().value())),
                grams(grain),
                smeltedInput.signum() == 0 ? null : percent(smeltedInput.subtract(grain), smeltedInput),
                (int) smelted.stream().filter(l -> l.lossAboveTolerance(tolerance)).count(),
                money(soldCost), money(received), money(profit),
                soldCost.signum() == 0 ? null : percent(profit, soldCost), lossLots(smelted, tolerance));
    }

    private List<LossLot> lossLots(List<SmeltingLot> smelted, BigDecimal tolerance) {
        return smelted.stream().filter(l -> l.lossAboveTolerance(tolerance))
                .sorted(Comparator.comparing(SmeltingLot::lossPercent).reversed())
                .map(l -> new LossLot(l.id(), l.number(), l.lossPercent().setScale(2, RoundingMode.HALF_UP),
                        grams(l.lossGrams()),
                        money(l.cost().amount().multiply(l.lossPercent()).divide(BigDecimal.valueOf(100), 2,
                                RoundingMode.HALF_UP)),
                        l.smeltedAt(), users.byId(l.createdBy()).map(u -> u.name()).orElse(null)))
                .toList();
    }

    private static InProcess inProcess(List<SmeltingLot> unsold) {
        return new InProcess(unsold.size(), grams(sum(unsold, l -> l.fineGrams().value())),
                money(sum(unsold, l -> l.cost().amount())));
    }

    /** Ages: 0–7, 8–15, 16–30 and more than 30 days. */
    private List<VaultAge> vault(UUID branch, Set<UUID> allBranches) {
        List<PurchasePorts.VaultItem> items = new ArrayList<>();
        for (UUID b : branch == null ? allBranches : Set.of(branch)) {
            items.addAll(purchases.inVault(b));
        }
        Instant now = clock.instant();
        Set<UUID> ids = items.stream().map(PurchasePorts.VaultItem::purchaseId).collect(Collectors.toSet());
        Map<UUID, Instant> boughtAt = new HashMap<>();
        if (!ids.isEmpty()) {
            purchases.between(branch, now.minus(Duration.ofDays(RETURNING_WINDOW_DAYS)), now.plusSeconds(1)).stream()
                    .filter(p -> ids.contains(p.id())).forEach(p -> boughtAt.put(p.id(), p.createdAt()));
        }
        String[] buckets = {"0–7 días", "8–15 días", "16–30 días", "Más de 30 días"};
        Map<String, List<PurchaseLine>> byBucket = new LinkedHashMap<>();
        for (String b : buckets) {
            byBucket.put(b, new ArrayList<>());
        }
        for (PurchasePorts.VaultItem item : items) {
            Instant at = boughtAt.get(item.purchaseId());
            long age = at == null ? Long.MAX_VALUE : Duration.between(at, now).toDays();
            String bucket = age <= 7 ? buckets[0] : age <= 15 ? buckets[1] : age <= 30 ? buckets[2] : buckets[3];
            byBucket.get(bucket).add(item.line());
        }
        return byBucket.entrySet().stream().map(e -> new VaultAge(e.getKey(), e.getValue().size(),
                grams(sum(e.getValue(), l -> l.fineGrams().value())), money(sum(e.getValue(), l -> l.value().amount()))))
                .toList();
    }

    private Cash cash(UUID branch, Instant start, Instant end) {
        List<Shift> open = shifts.allOpen(branch);
        BigDecimal expected = open.stream().map(s -> CashMovement.expectedCash(s, cash.byShift(s.id())).amount())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        List<Shift> closed = shifts.between(branch, start, end).stream()
                .filter(s -> !s.isOpen() && s.difference() != null).toList();
        BigDecimal shortages = closed.stream().map(Shift::difference).filter(d -> d.signum() < 0)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal surpluses = closed.stream().map(Shift::difference).filter(d -> d.signum() > 0)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new Cash(open.size(), money(expected), closed.size(), money(shortages), money(surpluses));
    }

    // ---------- Helpers ----------

    /** Price of a fine gram in force at a moment: the last quote taken before it. */
    private static final class QuoteBook {
        private final TreeMap<Instant, BigDecimal> byTime = new TreeMap<>();

        QuoteBook(List<ReferenceQuote> found) {
            found.forEach(q -> byTime.put(q.quotedAt(), q.fineGramPrice().amount()));
        }

        BigDecimal priceAt(Instant at) {
            Map.Entry<Instant, BigDecimal> e = byTime.floorEntry(at);
            if (e != null) {
                return e.getValue();
            }
            // Bought before the first quote we have: the closest later one is still a fair reference.
            Map.Entry<Instant, BigDecimal> next = byTime.ceilingEntry(at);
            return next == null ? null : next.getValue();
        }
    }

    private static Instant startOf(LocalDate day) {
        return day.atStartOfDay(DashboardService.COLOMBIA).toInstant();
    }

    private static List<Purchase> within(List<Purchase> all, Instant from, Instant to) {
        return all.stream().filter(p -> !p.createdAt().isBefore(from) && p.createdAt().isBefore(to)).toList();
    }

    private static List<Purchase> confirmed(List<Purchase> all) {
        return all.stream().filter(p -> p.status() == Purchase.Status.CONFIRMED).toList();
    }

    private static List<PurchaseLine> lines(List<Purchase> ps) {
        return ps.stream().flatMap(p -> p.lines().stream()).toList();
    }

    private static BigDecimal paid(List<Purchase> ps) {
        return ps.stream().map(p -> p.paid().amount()).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static int count(List<SmeltingLot> found, SmeltingLot.Status status) {
        return (int) found.stream().filter(l -> l.status() == status).count();
    }

    private static <T> BigDecimal sum(List<T> items, Function<T, BigDecimal> value) {
        return items.stream().map(value).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static BigDecimal divide(BigDecimal a, BigDecimal b) {
        return a.divide(b, 6, RoundingMode.HALF_UP);
    }

    private static BigDecimal percent(BigDecimal part, BigDecimal whole) {
        return part.multiply(HUNDRED).divide(whole, 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal money(BigDecimal v) {
        return v.setScale(0, RoundingMode.HALF_UP);
    }

    private static BigDecimal grams(BigDecimal v) {
        return v.setScale(3, RoundingMode.HALF_UP);
    }
}
