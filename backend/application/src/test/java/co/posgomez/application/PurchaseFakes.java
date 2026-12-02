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

        public void changed(Entity entity, UUID id) { recorded.add(entity.name()); }
    }

    public static final class Sellers implements PurchasePorts.SellerRepository {
        public final Map<UUID, Seller> data = new LinkedHashMap<>();

        public void save(Seller s) { data.put(s.id(), s); }

        public Optional<Seller> byId(UUID id) { return Optional.ofNullable(data.get(id)); }

        public Optional<Seller> byDocument(Seller.DocumentType type, String number) {
            return data.values().stream().filter(s -> s.documentType() == type && s.documentNumber().equals(number))
                    .findFirst();
        }
    }

    public static final class Purchases implements PurchasePorts.PurchaseRepository {
        public final Map<UUID, Purchase> data = new LinkedHashMap<>();

        public void save(Purchase p) { data.put(p.id(), p); }

        public Optional<Purchase> byId(UUID id) { return Optional.ofNullable(data.get(id)); }

        public Optional<Purchase> byIdempotencyKey(UUID key) {
            return data.values().stream().filter(p -> p.idempotencyKey().equals(key)).findFirst();
        }

        public List<Purchase> latest(UUID branchId, int limit) {
            return data.values().stream().filter(p -> branchId == null || p.branchId().equals(branchId))
                    .sorted(Comparator.comparing(Purchase::createdAt).reversed()).limit(limit).toList();
        }
    }

    public static final class Shifts implements PurchasePorts.ShiftRepository {
        public final Map<UUID, Shift> data = new LinkedHashMap<>();

        public void save(Shift s) { data.put(s.id(), s); }

        public Optional<Shift> byId(UUID id) { return Optional.ofNullable(data.get(id)); }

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

    public static final class Numbers implements PurchasePorts.ReceiptNumbers {
        final Map<String, Long> next = new HashMap<>();

        public long next(String prefix) { return next.merge(prefix, 1L, Long::sum); }
    }
}
