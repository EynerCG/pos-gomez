package co.posgomez.local.station;

import co.posgomez.application.ChangeLog;
import co.posgomez.application.purchase.PurchasePorts;
import co.posgomez.application.smelting.SmeltingService;
import co.posgomez.application.sync.StationUpload;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * Builds the upload from the pending outbox rows and marks as sent what the cloud accepted. What the cloud rejected
 * (a conflict) is marked as sent with the reason, so it never blocks the rest and stays visible for review.
 */
@Component
public class OutboxUploader {

    private final OutboxJpa outbox;
    private final PurchasePorts.ShiftRepository shifts;
    private final PurchasePorts.SellerRepository sellers;
    private final PurchasePorts.PurchaseRepository purchases;
    private final PurchasePorts.CashMovementRepository cash;
    private final PurchasePorts.LedgerRepository ledger;
    private final SmeltingService.SmeltingRepository lots;

    OutboxUploader(OutboxJpa outbox, PurchasePorts.ShiftRepository shifts, PurchasePorts.SellerRepository sellers,
                   PurchasePorts.PurchaseRepository purchases, PurchasePorts.CashMovementRepository cash,
                   PurchasePorts.LedgerRepository ledger, SmeltingService.SmeltingRepository lots) {
        this.lots = lots;
        this.outbox = outbox;
        this.shifts = shifts;
        this.sellers = sellers;
        this.purchases = purchases;
        this.cash = cash;
        this.ledger = ledger;
    }

    public long pending() {
        return outbox.countBySentAtMsIsNull();
    }

    public long rejected() {
        return outbox.countBySentAtMsIsNotNullAndLastErrorIsNotNull();
    }

    /** @param send sends the upload to the cloud and returns what it accepted and rejected */
    public void upload(Function<StationUpload, StationUpload.Result> send) {
        List<OutboxEntity> rows = outbox.findTop500BySentAtMsIsNullOrderByCreatedAtMsAsc();
        if (rows.isEmpty()) {
            return;
        }
        StationUpload upload = new StationUpload(
                load(rows, ChangeLog.Entity.SHIFT, shifts::byId),
                load(rows, ChangeLog.Entity.SELLER, sellers::byId),
                load(rows, ChangeLog.Entity.PURCHASE, purchases::byId),
                load(rows, ChangeLog.Entity.CASH_MOVEMENT, cash::byId),
                load(rows, ChangeLog.Entity.LEDGER_MOVEMENT, ledger::byId),
                load(rows, ChangeLog.Entity.SMELTING_LOT, lots::byId));
        Set<String> accepted = new HashSet<>();
        Map<String, String> rejected = new HashMap<>();
        if (!upload.isEmpty()) {
            StationUpload.Result result = send.apply(upload);
            result.accepted().forEach(id -> accepted.add(id.toString()));
            result.rejected().forEach(r -> rejected.put(r.id().toString(), r.reason()));
        }
        long now = System.currentTimeMillis();
        for (OutboxEntity row : rows) {
            row.attempts++;
            if (accepted.contains(row.entityId)) {
                row.sentAtMs = now;
                row.lastError = null;
            } else if (rejected.containsKey(row.entityId)) {
                row.sentAtMs = now;
                row.lastError = "Rechazado por la nube: " + rejected.get(row.entityId);
            } else if (row.lastError == null) {
                row.lastError = "La nube no confirmó este cambio";
            }
            outbox.save(row);
        }
    }

    /** Several rows may point to the same entity (for example, a shift opened and closed): it goes only once. */
    private static <T> List<T> load(List<OutboxEntity> rows, ChangeLog.Entity type,
                                    Function<UUID, Optional<T>> finder) {
        return rows.stream().filter(r -> r.entity.equals(type.name())).map(r -> r.entityId).distinct()
                .map(id -> finder.apply(UUID.fromString(id))).flatMap(Optional::stream).toList();
    }
}
