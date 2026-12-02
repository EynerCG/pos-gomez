package co.posgomez.local.station;

import co.posgomez.application.ChangeLog;
import co.posgomez.application.purchase.PurchasePorts;
import co.posgomez.application.smelting.SmeltingService;
import co.posgomez.application.sync.StationUpload;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * Builds the upload from the pending outbox rows and marks as sent what the cloud accepted.
 * A row whose entity no longer exists is marked with an error and never blocks the rest.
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

    /** @param send sends the upload to the cloud and returns the accepted identifiers */
    public void upload(Function<StationUpload, List<UUID>> send) {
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
        if (!upload.isEmpty()) {
            send.apply(upload).forEach(id -> accepted.add(id.toString()));
        }
        long now = System.currentTimeMillis();
        for (OutboxEntity row : rows) {
            row.attempts++;
            if (accepted.contains(row.entityId)) {
                row.sentAtMs = now;
                row.lastError = null;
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
