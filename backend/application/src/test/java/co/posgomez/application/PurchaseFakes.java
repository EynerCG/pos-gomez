package co.posgomez.application;

import co.posgomez.application.purchase.PurchasePorts;
import co.posgomez.domain.cash.CashMovement;
import co.posgomez.domain.cash.Shift;
import co.posgomez.domain.ledger.LedgerMovement;
import co.posgomez.domain.purchase.Purchase;
import co.posgomez.domain.purchase.Seller;
import co.posgomez.domain.security.Scope;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/** In-memory adapters for purchases, shifts and the ledger. */
public final class PurchaseFakes {

    private PurchaseFakes() {
    }

    /** Fixed operating point: a station of a branch, or the web when the station is null. */
    public static final class FixedPoint implements OperatingPoint {
        private final UUID branchId;
        private final UUID stationId;
        private final String prefix;

        public FixedPoint(UUID branchId, UUID stationId, String prefix) {
            this.branchId = branchId;
            this.stationId = stationId;
            this.prefix = prefix;
        }

        public Location locate(Scope who, UUID requestedBranch) {
            who.requireBranch(branchId);
            return new Location(branchId, stationId, prefix);
        }
    }

    public static final class Changes implements ChangeLog {
        public final List<String> recorded = new ArrayList<>();

        public void changed(Entity entity, UUID id, UUID branchId) { recorded.add(entity.name()); }
    }

    public static final class Sellers implements PurchasePorts.SellerRepository {
        public final Map<UUID, Seller> data = new LinkedHashMap<>();

        public void save(Seller s) { data.put(s.id(), s); }

        public Optional<Seller> byId(UUID id) { return Optional.ofNullable(data.get(id)); }

        public List<Seller> search(String text, co.posgomez.application.Page page) {
            String t = text.toLowerCase(java.util.Locale.ROOT);
            return data.values().stream().filter(s -> !s.isMerged())
                    .filter(s -> s.name().toLowerCase(java.util.Locale.ROOT).contains(t)
                    || s.documentNumber().toLowerCase(java.util.Locale.ROOT).contains(t))
                    .sorted(Comparator.comparing(Seller::name)).skip(page.offset()).limit(page.size()).toList();
        }

        public Optional<Seller> byDocument(Seller.DocumentType type, String number) {
            return data.values().stream().filter(s -> s.documentType() == type && s.documentNumber().equals(number))
                    .findFirst();
        }
    }

    public static final class Purchases implements PurchasePorts.PurchaseRepository {
        public final Map<UUID, Purchase> data = new LinkedHashMap<>();
        public final Map<UUID, UUID> lotOfLine = new HashMap<>();

        public List<Purchase> between(UUID branchId, java.time.Instant from, java.time.Instant to) {
            return data.values().stream().filter(p -> (branchId == null || p.branchId().equals(branchId))
                    && !p.createdAt().isBefore(from) && p.createdAt().isBefore(to)).toList();
        }

        public List<PurchasePorts.VaultItem> inVault(UUID branchId) {
            return data.values().stream()
                    .filter(p -> p.branchId().equals(branchId) && p.status() == Purchase.Status.CONFIRMED)
                    .flatMap(p -> p.lines().stream().filter(l -> !lotOfLine.containsKey(l.id()))
                            .map(l -> new PurchasePorts.VaultItem(p.id(), p.number(), p.branchId(), l)))
                    .toList();
        }

        public void assignToLot(java.util.Collection<UUID> lineIds, UUID lotId) {
            lineIds.forEach(id -> lotOfLine.put(id, lotId));
        }

        public void releaseFromLot(java.util.Collection<UUID> lineIds, UUID lotId) {
            lineIds.forEach(id -> lotOfLine.remove(id, lotId));
        }

        public long highestNumber(String prefix) {
            return data.values().stream().map(Purchase::number)
                    .filter(n -> n.startsWith(prefix + "-") && n.length() == prefix.length() + 7)
                    .mapToLong(n -> Long.parseLong(n.substring(prefix.length() + 1))).max().orElse(0);
        }

        public Optional<UUID> lotOfLine(UUID lineId) {
            return Optional.ofNullable(lotOfLine.get(lineId));
        }

        public boolean anyLineInLot(UUID purchaseId) {
            return data.get(purchaseId).lines().stream().anyMatch(l -> lotOfLine.containsKey(l.id()));
        }

        public void save(Purchase p) { data.put(p.id(), p); }

        public Optional<Purchase> byId(UUID id) { return Optional.ofNullable(data.get(id)); }

        public Optional<Purchase> byIdempotencyKey(UUID key) {
            return data.values().stream().filter(p -> p.idempotencyKey().equals(key)).findFirst();
        }

        public List<Purchase> bySeller(UUID sellerId) {
            return data.values().stream().filter(p -> p.sellerId().equals(sellerId)).toList();
        }

        public List<Purchase> latest(UUID branchId, co.posgomez.application.Page page) {
            return data.values().stream().filter(p -> branchId == null || p.branchId().equals(branchId))
                    .sorted(Comparator.comparing(Purchase::createdAt).reversed()).skip(page.offset())
                    .limit(page.size()).toList();
        }
    }

    public static final class Shifts implements PurchasePorts.ShiftRepository {
        public final Map<UUID, Shift> data = new LinkedHashMap<>();

        public void save(Shift s) { data.put(s.id(), s); }

        public Optional<Shift> byId(UUID id) { return Optional.ofNullable(data.get(id)); }

        public List<Shift> latest(UUID branchId, co.posgomez.application.Page page) {
            return data.values().stream().filter(s -> branchId == null || s.branchId().equals(branchId))
                    .sorted(Comparator.comparing(Shift::openedAt).reversed()).skip(page.offset())
                    .limit(page.size()).toList();
        }

        public List<Shift> between(UUID branchId, java.time.Instant from, java.time.Instant to) {
            return data.values().stream().filter(s -> (branchId == null || s.branchId().equals(branchId))
                    && !s.openedAt().isBefore(from) && s.openedAt().isBefore(to)).toList();
        }

        public List<Shift> allOpen(UUID branchId) {
            return data.values().stream().filter(s -> s.isOpen() && (branchId == null || s.branchId().equals(branchId)))
                    .toList();
        }

        public Optional<Shift> openFor(UUID branchId, UUID stationId) {
            return data.values().stream().filter(s -> s.isOpen() && s.branchId().equals(branchId)
                    && Objects.equals(s.stationId(), stationId)).findFirst();
        }
    }

    public static final class Cash implements PurchasePorts.CashMovementRepository {
        public final Map<UUID, CashMovement> data = new LinkedHashMap<>();

        public void save(CashMovement m) { data.put(m.id(), m); }

        public Optional<CashMovement> byId(UUID id) { return Optional.ofNullable(data.get(id)); }

        public List<CashMovement> byShift(UUID shiftId) {
            return data.values().stream().filter(m -> m.shiftId().equals(shiftId)).toList();
        }
    }

    public static final class Ledger implements PurchasePorts.LedgerRepository {
        public final Map<UUID, LedgerMovement> data = new LinkedHashMap<>();

        public void save(LedgerMovement m) { data.put(m.id(), m); }

        public Optional<LedgerMovement> byId(UUID id) { return Optional.ofNullable(data.get(id)); }

        public List<PurchasePorts.Balance> balances(UUID branchId) {
            Map<List<UUID>, List<LedgerMovement>> groups = data.values().stream()
                    .filter(m -> branchId == null || m.branchId().equals(branchId))
                    .collect(Collectors.groupingBy(m -> List.of(m.branchId(), m.karatId())));
            return groups.entrySet().stream().map(e -> {
                BigDecimal grams = BigDecimal.ZERO;
                BigDecimal fine = BigDecimal.ZERO;
                for (LedgerMovement m : e.getValue()) {
                    int sign = m.direction() == LedgerMovement.Direction.IN ? 1 : -1;
                    grams = grams.add(m.grossGrams().value().multiply(BigDecimal.valueOf(sign)));
                    fine = fine.add(m.fineGrams().value().multiply(BigDecimal.valueOf(sign)));
                }
                return new PurchasePorts.Balance(e.getKey().get(0), e.getKey().get(1), grams, fine);
            }).toList();
        }
    }

    public static final class Lots implements co.posgomez.application.smelting.SmeltingService.SmeltingRepository {
        public final Map<UUID, co.posgomez.domain.smelting.SmeltingLot> data = new LinkedHashMap<>();

        public void save(co.posgomez.domain.smelting.SmeltingLot l) { data.put(l.id(), l); }

        public Optional<co.posgomez.domain.smelting.SmeltingLot> byId(UUID id) { return Optional.ofNullable(data.get(id)); }

        public List<co.posgomez.domain.smelting.SmeltingLot> latest(UUID branchId, co.posgomez.application.Page page) {
            return data.values().stream().filter(l -> branchId == null || l.branchId().equals(branchId))
                    .sorted(Comparator.comparing(co.posgomez.domain.smelting.SmeltingLot::createdAt).reversed())
                    .skip(page.offset()).limit(page.size()).toList();
        }

        public List<co.posgomez.domain.smelting.SmeltingLot> between(UUID branchId, java.time.Instant from,
                                                                      java.time.Instant to) {
            return data.values().stream().filter(l -> (branchId == null || l.branchId().equals(branchId))
                    && !l.createdAt().isBefore(from) && l.createdAt().isBefore(to)).toList();
        }

        public List<co.posgomez.domain.smelting.SmeltingLot> unsold(UUID branchId) {
            return data.values().stream().filter(l -> (branchId == null || l.branchId().equals(branchId))
                    && l.status() != co.posgomez.domain.smelting.SmeltingLot.Status.SOLD
                    && l.status() != co.posgomez.domain.smelting.SmeltingLot.Status.CANCELLED).toList();
        }

        public long highestNumber(String series) {
            return data.values().stream().map(l -> l.number()).filter(n -> n.startsWith(series))
                    .mapToLong(n -> Long.parseLong(n.substring(series.length()))).max().orElse(0);
        }
    }

    public static final class Numbers implements PurchasePorts.ReceiptNumbers {
        final Map<String, Long> next = new HashMap<>();

        public long next(String prefix) { return next.merge(prefix, 1L, Long::sum); }

        public long last(String prefix) { return next.getOrDefault(prefix, 0L); }

        public void setLast(String prefix, long last) { next.put(prefix, last); }
    }
}
