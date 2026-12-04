package co.posgomez.api.smelting;

import co.posgomez.api.purchase.PurchaseViews;
import co.posgomez.application.ChangeLog;
import co.posgomez.application.OperatingPoint;
import co.posgomez.application.gold.SettingsService;
import co.posgomez.application.purchase.PurchasePorts;
import co.posgomez.application.security.AuditLog;
import co.posgomez.application.smelting.SmeltingService;
import co.posgomez.domain.common.Grams;
import co.posgomez.domain.common.Money;
import co.posgomez.domain.security.Scope;
import co.posgomez.domain.smelting.SmeltingLot;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Crucible lots and their sale to the refinery. The same in the cloud and on the station. */
@RestController
@RequestMapping("/api/smelting")
class SmeltingController {

    private final SmeltingService smelting;

    SmeltingController(SmeltingService smelting) {
        this.smelting = smelting;
    }

    /** Purchased items of the branch still in the vault, ready for the crucible. */
    @GetMapping("/available")
    @Transactional(readOnly = true)
    List<VaultItemView> available(Scope who, @RequestParam(required = false) UUID branchId) {
        return smelting.available(who, branchId).stream().map(VaultItemView::of).toList();
    }

    @PostMapping("/lots")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    LotView create(Scope who, @Valid @RequestBody NewLot body) {
        return LotView.of(smelting.create(who, body.branchId(), body.purchaseLineIds(), body.notes()));
    }

    @GetMapping("/lots")
    @Transactional(readOnly = true)
    List<LotView> latest(Scope who, @RequestParam(required = false) UUID branchId,
                         @RequestParam(defaultValue = "50") int limit, @RequestParam(defaultValue = "0") int page) {
        return smelting.latest(who, branchId, page, limit).stream().map(LotView::of).toList();
    }

    @GetMapping("/lots/{id}")
    @Transactional(readOnly = true)
    LotView get(Scope who, @PathVariable UUID id) {
        return LotView.of(smelting.get(who, id));
    }

    /** Only before smelting: the items go back to the vault. */
    @PostMapping("/lots/{id}/cancel")
    @Transactional
    LotView cancel(Scope who, @PathVariable UUID id, @Valid @RequestBody CancelBody body) {
        return LotView.of(smelting.cancel(who, id, body.reason()));
    }

    @PostMapping("/lots/{id}/smelt")
    @Transactional
    LotView smelt(Scope who, @PathVariable UUID id, @Valid @RequestBody SmeltBody body) {
        return LotView.of(smelting.recordSmelting(who, id, new Grams(body.grainGrams()),
                Boolean.TRUE.equals(body.confirmHighLoss())));
    }

    @PostMapping("/lots/{id}/grain")
    @Transactional
    LotView correctGrain(Scope who, @PathVariable UUID id, @Valid @RequestBody GrainCorrectionBody body) {
        return LotView.of(smelting.correctGrain(who, id, new Grams(body.grainGrams()), body.reason(),
                Boolean.TRUE.equals(body.confirmHighLoss())));
    }

    @PostMapping("/lots/{id}/assay")
    @Transactional
    LotView assay(Scope who, @PathVariable UUID id, @Valid @RequestBody AssayBody body) {
        return LotView.of(smelting.recordAssay(who, id, body.purityThousandths(), body.source()));
    }

    @PostMapping("/lots/{id}/sell")
    @Transactional
    LotView sell(Scope who, @PathVariable UUID id, @Valid @RequestBody SaleBody body) {
        return LotView.of(smelting.sell(who, id, body.buyer(), body.buyerTaxId(), body.fineGramsSettled(),
                Money.cop(body.pricePerFineGram()), body.deductions() == null ? null : Money.cop(body.deductions())));
    }

    // ---------- Bodies and views ----------

    record NewLot(UUID branchId, @NotEmpty List<UUID> purchaseLineIds, String notes) {
    }

    /** @param confirmHighLoss true when the person checked a weight that gives a loss above 10 % */
    record SmeltBody(@NotNull @Positive BigDecimal grainGrams, Boolean confirmHighLoss) {
    }

    record GrainCorrectionBody(@NotNull @Positive BigDecimal grainGrams, @NotBlank String reason,
                               Boolean confirmHighLoss) {
    }

    record CancelBody(@NotBlank String reason) {
    }

    record AssayBody(@Min(1) @Max(1000) int purityThousandths, String source) {
    }

    /** @param fineGramsSettled empty to use the fine grams of the lot */
    record SaleBody(@NotBlank String buyer, String buyerTaxId, @Positive BigDecimal fineGramsSettled,
                    @NotNull @Positive BigDecimal pricePerFineGram, @PositiveOrZero BigDecimal deductions) {
    }

    record VaultItemView(UUID purchaseId, String purchaseNumber, PurchaseViews.LineView line) {
        static VaultItemView of(PurchasePorts.VaultItem i) {
            return new VaultItemView(i.purchaseId(), i.purchaseNumber(), PurchaseViews.LineView.of(i.line()));
        }
    }

    record InputView(UUID purchaseLineId, UUID purchaseId, UUID karatId, int purityThousandths, BigDecimal netGrams,
                     BigDecimal fineGrams, BigDecimal cost) {
    }

    record SaleView(String buyer, String buyerTaxId, BigDecimal fineGramsSettled, BigDecimal pricePerFineGram,
                    BigDecimal deductions, BigDecimal amountReceived, Instant soldAt) {
    }

    record LotView(UUID id, String number, UUID branchId, SmeltingLot.Status status, List<InputView> inputs,
                   BigDecimal inputGrams, BigDecimal estimatedFineGrams, BigDecimal cost, BigDecimal grainGrams,
                   BigDecimal lossGrams, BigDecimal lossPercent, boolean lossAboveTolerance, Integer assayedThousandths,
                   BigDecimal fineGrams, SaleView sale, BigDecimal profit, String notes, Instant createdAt,
                   SmeltingLot.Cancellation cancellation) {
        static LotView of(SmeltingService.LotView v) {
            SmeltingLot l = v.lot();
            SmeltingLot.Sale s = l.sale();
            return new LotView(l.id(), l.number(), l.branchId(), l.status(),
                    l.inputs().stream().map(i -> new InputView(i.purchaseLineId(), i.purchaseId(), i.karatId(),
                            i.purity().thousandths(), i.netGrams().value(), i.fineGrams().value(), i.cost().amount()))
                            .toList(),
                    l.inputNetGrams().value(), l.estimatedFineGrams().value(), l.cost().amount(),
                    l.grainGrams() == null ? null : l.grainGrams().value(), l.lossGrams(), l.lossPercent(),
                    v.lossAboveTolerance(), l.assayedPurity() == null ? null : l.assayedPurity().thousandths(),
                    l.fineGrams().value(),
                    s == null ? null : new SaleView(s.buyer(), s.buyerTaxId(), s.fineGramsSettled().value(),
                            s.pricePerFineGram().amount(), s.deductions().amount(), s.amountReceived().amount(), s.soldAt()),
                    l.profit(), l.notes(), l.createdAt(), l.cancellation());
        }
    }

    @Configuration
    static class SmeltingUseCases {

        @Bean
        SmeltingService smeltingService(SmeltingService.SmeltingRepository lots, PurchasePorts.PurchaseRepository purchases,
                                        PurchasePorts.LedgerRepository ledger, PurchasePorts.ReceiptNumbers numbers,
                                        SettingsService settings, OperatingPoint operatingPoint, AuditLog audit,
                                        ChangeLog changes, Clock clock) {
            return new SmeltingService(lots, purchases, ledger, numbers, settings, operatingPoint, audit, changes, clock);
        }
    }
}
