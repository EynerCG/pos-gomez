package co.posgomez.application.smelting;

import co.posgomez.application.Page;
import co.posgomez.application.ChangeLog;
import co.posgomez.application.NotFoundException;
import co.posgomez.application.OperatingPoint;
import co.posgomez.application.gold.SettingsService;
import co.posgomez.application.purchase.PurchasePorts;
import co.posgomez.application.security.AuditLog;
import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.common.Grams;
import co.posgomez.domain.common.Money;
import co.posgomez.domain.common.Purity;
import co.posgomez.domain.ledger.LedgerMovement;
import co.posgomez.domain.purchase.PurchaseLine;
import co.posgomez.domain.security.Permission;
import co.posgomez.domain.security.Scope;
import co.posgomez.domain.smelting.SmeltingLot;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Smelting and sale to the refinery (milestone 7): pick purchased items from the vault, smelt them, record the
 * grain and the loss, optionally the assay, and the refinery settlement with the profit of the lot.
 */
public class SmeltingService {

    private final SmeltingRepository lots;
    private final PurchasePorts.PurchaseRepository purchases;
    private final PurchasePorts.LedgerRepository ledger;
    private final PurchasePorts.ReceiptNumbers numbers;
    private final SettingsService settings;
    private final OperatingPoint operatingPoint;
    private final AuditLog audit;
    private final ChangeLog changes;
    private final Clock clock;

    public SmeltingService(SmeltingRepository lots, PurchasePorts.PurchaseRepository purchases,
                           PurchasePorts.LedgerRepository ledger, PurchasePorts.ReceiptNumbers numbers,
                           SettingsService settings, OperatingPoint operatingPoint, AuditLog audit, ChangeLog changes,
                           Clock clock) {
        this.lots = lots;
        this.purchases = purchases;
        this.ledger = ledger;
        this.numbers = numbers;
        this.settings = settings;
        this.operatingPoint = operatingPoint;
        this.audit = audit;
        this.changes = changes;
        this.clock = clock;
    }

    public interface SmeltingRepository {
        void save(SmeltingLot lot);

        Optional<SmeltingLot> byId(UUID id);

        /** @param branchId null for every branch; most recent first */
        List<SmeltingLot> latest(UUID branchId, Page page);

        /** Highest sequence used in the lot numbers of a series (PREFIX-L000123 → 123); 0 if none. */
        long highestNumber(String series);

        /** Lots created in [from, to). @param branchId null for every branch */
        List<SmeltingLot> between(UUID branchId, Instant from, Instant to);

        /** Lots not yet sold nor cancelled (in the crucible, smelted or assayed), of any date. */
        List<SmeltingLot> unsold(UUID branchId);
    }

    /** @param lossAboveTolerance the crucible lost more than the configured tolerance: review it */
    public record LotView(SmeltingLot lot, boolean lossAboveTolerance) {
    }

    /** Purchased items of the branch still in the vault, ready to go into a crucible. */
    public List<PurchasePorts.VaultItem> available(Scope who, UUID requestedBranch) {
        who.require(Permission.SMELT_AND_SELL_LOTS);
        return purchases.inVault(operatingPoint.locate(who, requestedBranch).branchId());
    }

    public LotView create(Scope who, UUID requestedBranch, List<UUID> lineIds, String notes) {
        who.require(Permission.SMELT_AND_SELL_LOTS);
        if (lineIds == null || lineIds.isEmpty()) {
            throw new BusinessRuleException("Elige las piezas que entran al crisol");
        }
        OperatingPoint.Location where = operatingPoint.locate(who, requestedBranch);
        Map<UUID, PurchasePorts.VaultItem> inVault = purchases.inVault(where.branchId()).stream()
                .collect(Collectors.toMap(i -> i.line().id(), Function.identity()));
        List<SmeltingLot.Input> inputs = new ArrayList<>();
        for (UUID lineId : new HashSet<>(lineIds)) {
            PurchasePorts.VaultItem item = inVault.get(lineId);
            if (item == null) {
                throw new BusinessRuleException("Una de las piezas no está en la bóveda de esta sede");
            }
            PurchaseLine l = item.line();
            inputs.add(new SmeltingLot.Input(l.id(), item.purchaseId(), l.karatId(), l.purity(), l.netGrams(),
                    l.fineGrams(), l.value()));
        }
        Instant now = clock.instant();
        String series = where.prefix() + "L";
        SmeltingLot lot = SmeltingLot.create(where.prefix() + "-L" + String.format("%06d", numbers.next(series)),
                where.branchId(), where.stationId(), inputs, notes, who.userId(), now);
        lots.save(lot);
        changes.changed(ChangeLog.Entity.SMELTING_LOT, lot.id(), lot.branchId());
        purchases.assignToLot(inputs.stream().map(SmeltingLot.Input::purchaseLineId).toList(), lot.id());
        for (SmeltingLot.Input i : inputs) {
            LedgerMovement out = LedgerMovement.of(lot.branchId(), i.karatId(), i.purity(), i.netGrams(), i.fineGrams(),
                    LedgerMovement.Direction.OUT, LedgerMovement.Type.SMELTING, lot.id(), now);
            ledger.save(out);
            changes.changed(ChangeLog.Entity.LEDGER_MOVEMENT, out.id(), out.branchId());
        }
        audit.record(who, lot.branchId(), "CREATE_LOT", "smelting_lot", lot.id(), lot.number() + ": " + inputs.size()
                + " piezas, " + lot.inputNetGrams().value() + " g, costo $" + lot.cost().amount());
        return view(lot);
    }

    public LotView recordSmelting(Scope who, UUID lotId, Grams grain) {
        return recordSmelting(who, lotId, grain, false);
    }

    /** @param confirmHighLoss the person checked a grain weight that gives a very high loss */
    public LotView recordSmelting(Scope who, UUID lotId, Grams grain, boolean confirmHighLoss) {
        SmeltingLot lot = lot(who, lotId).smelted(grain, clock.instant(), confirmHighLoss);
        save(who, lot, "SMELT_LOT", "Granalla " + grain.value() + " g, merma " + lot.lossPercent() + " %");
        return view(lot);
    }

    /**
     * Fixes a grain weight typed wrong, before the assay and the sale. Only who authorizes exceptions, with a reason
     * that stays in the audit next to the old and the new weight.
     */
    public LotView correctGrain(Scope who, UUID lotId, Grams grain, String reason, boolean confirmHighLoss) {
        who.require(Permission.AUTHORIZE_EXCEPTIONS);
        if (reason == null || reason.isBlank()) {
            throw new BusinessRuleException("Escribe por qué se corrige el peso del grano");
        }
        SmeltingLot before = lot(who, lotId);
        SmeltingLot lot = before.grainCorrected(grain, confirmHighLoss);
        save(who, lot, "CORRECT_GRAIN", "Granalla de " + before.grainGrams().value() + " g a " + grain.value()
                + " g, merma " + before.lossPercent() + " % a " + lot.lossPercent() + " %. Motivo: " + reason.strip());
        return view(lot);
    }

    public LotView recordAssay(Scope who, UUID lotId, int purityThousandths, String source) {
        SmeltingLot lot = lot(who, lotId).assayed(new Purity(purityThousandths), source);
        save(who, lot, "ASSAY_LOT", "Ley ensayada " + purityThousandths + "‰ (" + lot.assaySource() + ")");
        return view(lot);
    }

    /** @param fineGramsSettled fine grams the refinery recognizes; null to use those of the lot */
    public LotView sell(Scope who, UUID lotId, String buyer, String buyerTaxId, BigDecimal fineGramsSettled,
                        Money pricePerFineGram, Money deductions) {
        SmeltingLot current = lot(who, lotId);
        Grams fine = fineGramsSettled == null ? current.fineGrams() : new Grams(fineGramsSettled);
        SmeltingLot sold = current.sold(SmeltingLot.Sale.settle(buyer, buyerTaxId, fine, pricePerFineGram,
                deductions == null ? Money.ZERO : deductions, clock.instant(), who.userId()));
        save(who, sold, "SELL_LOT", "Vendido a " + sold.sale().buyer() + " por $" + sold.sale().amountReceived().amount()
                + ", ganancia $" + sold.profit());
        return view(sold);
    }

    /**
     * Undoes a lot made by mistake, only before smelting: its items go back to the vault and to the ledger.
     */
    public LotView cancel(Scope who, UUID lotId, String reason) {
        Instant now = clock.instant();
        SmeltingLot cancelled = lot(who, lotId).cancelled(reason, who.userId(), now);
        purchases.releaseFromLot(cancelled.inputs().stream().map(SmeltingLot.Input::purchaseLineId).toList(),
                cancelled.id());
        for (SmeltingLot.Input i : cancelled.inputs()) {
            LedgerMovement back = LedgerMovement.of(cancelled.branchId(), i.karatId(), i.purity(), i.netGrams(),
                    i.fineGrams(), LedgerMovement.Direction.IN, LedgerMovement.Type.SMELTING_CANCEL, cancelled.id(), now);
            ledger.save(back);
            changes.changed(ChangeLog.Entity.LEDGER_MOVEMENT, back.id(), back.branchId());
        }
        save(who, cancelled, "CANCEL_LOT", "Anulado: " + cancelled.cancellation().reason());
        return view(cancelled);
    }

    public LotView get(Scope who, UUID lotId) {
        return view(lot(who, lotId));
    }

    public List<LotView> latest(Scope who, UUID branchId, int limit) {
        return latest(who, branchId, 0, limit);
    }

    /** Newest first, a page at a time (up to 500 per page). */
    public List<LotView> latest(Scope who, UUID branchId, int page, int size) {
        UUID branch = who.allBranches() ? branchId : who.branchId().orElseThrow();
        if (branch != null) {
            who.requireBranch(branch);
        }
        return lots.latest(branch, Page.of(page, size, 500)).stream().map(this::view).toList();
    }

    private SmeltingLot lot(Scope who, UUID lotId) {
        who.require(Permission.SMELT_AND_SELL_LOTS);
        SmeltingLot lot = lots.byId(lotId).orElseThrow(() -> new NotFoundException("No existe el lote"));
        who.requireBranch(lot.branchId());
        return lot;
    }

    private void save(Scope who, SmeltingLot lot, String action, String detail) {
        lots.save(lot);
        changes.changed(ChangeLog.Entity.SMELTING_LOT, lot.id(), lot.branchId());
        audit.record(who, lot.branchId(), action, "smelting_lot", lot.id(), lot.number() + ": " + detail);
    }

    private LotView view(SmeltingLot lot) {
        return new LotView(lot, lot.lossAboveTolerance(settings.get().smeltingLossTolerance()));
    }
}
