package co.posgomez.api.purchase;

import co.posgomez.application.ChangeLog;
import co.posgomez.application.NotFoundException;
import co.posgomez.application.OperatingPoint;
import co.posgomez.application.cash.ShiftService;
import co.posgomez.application.gold.GoldPorts;
import co.posgomez.application.gold.SettingsService;
import co.posgomez.application.purchase.NumberingService;
import co.posgomez.application.purchase.PurchasePorts;
import co.posgomez.application.purchase.PurchaseService;
import co.posgomez.application.security.AuditLog;
import co.posgomez.domain.cash.CashMovement;
import co.posgomez.domain.common.Money;
import co.posgomez.domain.purchase.PurchaseLine;
import com.fasterxml.jackson.annotation.JsonAlias;
import co.posgomez.domain.common.WeightUnit;
import co.posgomez.domain.purchase.Seller;
import co.posgomez.domain.security.Scope;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.UUID;

/**
 * Gold purchases, cash shifts and the vault. The same in the cloud and on the station: on the station everything
 * is stored locally and uploaded later through the outbox. {@code branchId} is only used by the owner in the cloud.
 */
@RestController
@RequestMapping("/api")
class PurchaseController {

    private final PurchaseService purchases;
    private final ShiftService shifts;
    private final NumberingService numbering;

    PurchaseController(PurchaseService purchases, ShiftService shifts, NumberingService numbering) {
        this.purchases = purchases;
        this.shifts = shifts;
        this.numbering = numbering;
    }

    // ---------- Sellers ----------

    /** By name or document (at least 2 characters). */
    @GetMapping("/sellers/search")
    @Transactional(readOnly = true)
    List<PurchaseViews.SellerView> searchSellers(Scope who, @RequestParam String q,
                                                 @RequestParam(defaultValue = "20") int limit,
                                                 @RequestParam(defaultValue = "0") int page) {
        return purchases.searchSellers(who, q, page, limit).stream().map(PurchaseViews.SellerView::of).toList();
    }

    /** Corrects the name or phone; the document does not change. */
    @PutMapping("/sellers/{id}")
    @Transactional
    PurchaseViews.SellerView updateSeller(Scope who, @PathVariable UUID id, @Valid @RequestBody SellerUpdateBody body) {
        return PurchaseViews.SellerView.of(purchases.updateSeller(who, id, body.name(), body.phone()));
    }

    /**
     * Only the owner: the duplicate's purchases move to this seller and the duplicate is no longer found.
     * Returns the seller that stays.
     */
    @PostMapping("/sellers/{id}/merge")
    @Transactional
    PurchaseViews.SellerView mergeSellers(Scope who, @PathVariable UUID id, @Valid @RequestBody MergeBody body) {
        return PurchaseViews.SellerView.of(purchases.mergeSellers(who, id, body.duplicateId()));
    }

    record MergeBody(@NotNull UUID duplicateId) {
    }

    @GetMapping("/sellers")
    @Transactional(readOnly = true)
    ResponseEntity<PurchaseViews.SellerView> findSeller(Scope who, @RequestParam Seller.DocumentType documentType,
                                                        @RequestParam String documentNumber) {
        return ResponseEntity.of(purchases.findSeller(who, documentType, documentNumber).map(PurchaseViews.SellerView::of));
    }

    // ---------- Purchases ----------

    @PostMapping("/purchases")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    PurchaseViews.PurchaseView register(Scope who, @Valid @RequestBody PurchaseBody body) {
        PurchaseService.SellerData seller = new PurchaseService.SellerData(body.seller().sellerId(),
                body.seller().documentType(), body.seller().documentNumber(), body.seller().name(), body.seller().phone(),
                Boolean.TRUE.equals(body.seller().dataConsent()));
        List<PurchaseService.LineData> lines = body.lines().stream()
                .map(l -> new PurchaseService.LineData(l.description(), l.karatId(), l.grossWeight(),
                        l.deductionWeight(), l.pricePerGram(), l.goldType(), l.pieces(), l.weightUnit(),
                        l.purityThousandths(), l.deductionPercent(), l.priceReason()))
                .toList();
        return PurchaseViews.PurchaseView.of(purchases.register(who,
                new PurchaseService.Request(body.idempotencyKey(), body.branchId(), seller, lines)));
    }

    @GetMapping("/purchases")
    @Transactional(readOnly = true)
    List<PurchaseViews.PurchaseView> latest(Scope who, @RequestParam(required = false) UUID branchId,
                                            @RequestParam(defaultValue = "50") int limit,
                                            @RequestParam(defaultValue = "0") int page) {
        return purchases.latest(who, branchId, page, limit).stream().map(PurchaseViews.PurchaseView::of).toList();
    }

    @GetMapping("/purchases/{id}")
    @Transactional(readOnly = true)
    PurchaseViews.PurchaseView get(Scope who, @PathVariable UUID id) {
        return PurchaseViews.PurchaseView.of(purchases.get(who, id));
    }

    @GetMapping("/purchases/{id}/receipt")
    @Transactional(readOnly = true)
    PurchaseViews.ReceiptView receipt(Scope who, @PathVariable UUID id) {
        return PurchaseViews.ReceiptView.of(purchases.receipt(who, id));
    }

    @PostMapping("/purchases/{id}/void")
    @Transactional
    PurchaseViews.PurchaseView voidPurchase(Scope who, @PathVariable UUID id, @Valid @RequestBody VoidBody body) {
        return PurchaseViews.PurchaseView.of(purchases.voidPurchase(who, id, body.reason()));
    }

    // ---------- Shifts ----------

    @PostMapping("/shifts/open")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    PurchaseViews.ShiftView open(Scope who, @Valid @RequestBody OpenBody body) {
        return PurchaseViews.ShiftView.of(shifts.open(who, body.branchId(), Money.cop(body.openingCash())));
    }

    /** History of open and closed shifts with their cash count. */
    @GetMapping("/shifts")
    @Transactional(readOnly = true)
    List<PurchaseViews.ShiftView> shiftHistory(Scope who, @RequestParam(required = false) UUID branchId,
                                               @RequestParam(defaultValue = "30") int limit,
                                               @RequestParam(defaultValue = "0") int page) {
        return shifts.history(who, branchId, page, limit).stream().map(PurchaseViews.ShiftView::of).toList();
    }

    @GetMapping("/shifts/{id}")
    @Transactional(readOnly = true)
    PurchaseViews.ShiftView shift(Scope who, @PathVariable UUID id) {
        return PurchaseViews.ShiftView.of(shifts.get(who, id));
    }

    @GetMapping("/shifts/current")
    @Transactional(readOnly = true)
    PurchaseViews.ShiftView current(Scope who, @RequestParam(required = false) UUID branchId) {
        return PurchaseViews.ShiftView.of(shifts.current(who, branchId), reference -> purchaseRef(who, reference));
    }

    /** Number and seller of the purchase a cash movement pays or returns; null if the reference is not one. */
    private PurchaseViews.PurchaseRef purchaseRef(Scope who, UUID reference) {
        try {
            PurchaseService.Receipt r = purchases.receipt(who, reference);
            return new PurchaseViews.PurchaseRef(r.purchase().number(), r.seller().name());
        } catch (NotFoundException e) {
            return null;
        }
    }

    @PostMapping("/shifts/current/movements")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    PurchaseViews.CashMovementView move(Scope who, @Valid @RequestBody MovementBody body) {
        return PurchaseViews.CashMovementView.of(shifts.move(who, body.branchId(), body.type(), Money.cop(body.amount()),
                body.note()));
    }

    @PostMapping("/shifts/current/close")
    @Transactional
    PurchaseViews.ShiftView close(Scope who, @Valid @RequestBody CloseBody body) {
        return PurchaseViews.ShiftView.of(shifts.close(who, body.branchId(), Money.cop(body.countedCash())));
    }

    // ---------- Receipt numbering (owner) ----------

    @GetMapping("/receipt-numbers")
    @Transactional(readOnly = true)
    NumberingService.Status numbering(Scope who, @RequestParam(required = false) UUID branchId) {
        return numbering.status(who, branchId);
    }

    /** To continue from paper receipt books; it only moves forward. */
    @PutMapping("/receipt-numbers/next")
    @Transactional
    NumberingService.Status setNext(Scope who, @Valid @RequestBody NextNumberBody body) {
        return numbering.setNextPurchaseNumber(who, body.branchId(), body.nextNumber());
    }

    /** Raises the counters to the highest number stored (for example after restoring an old backup). */
    @PostMapping("/receipt-numbers/repair")
    @Transactional
    NumberingService.Status repair(Scope who, @RequestParam(required = false) UUID branchId) {
        return numbering.repair(who, branchId);
    }

    // ---------- Vault ----------

    /** Gold in the vault per branch and karat (ledger balance). */
    @GetMapping("/vault")
    @Transactional(readOnly = true)
    List<PurchaseViews.BalanceView> vault(Scope who, @RequestParam(required = false) UUID branchId) {
        return purchases.vault(who, branchId).stream().map(PurchaseViews.BalanceView::of).toList();
    }

    // ---------- Bodies ----------

    /** @param dataConsent authorization to process personal data (Ley 1581); required for new sellers */
    record SellerBody(UUID sellerId, Seller.DocumentType documentType, String documentNumber, String name, String phone,
                      Boolean dataConsent) {
    }

    /**
     * @param pricePerGram agreed price; empty to use the current rate
     * @param goldType     empty for loose gold (the usual case); SMELTED for smelted gold
     * @param pieces       only for jewelry, for example 3 rings
     */
    /**
     * @param grossWeight     weight on the scale in {@code weightUnit} (also accepted as {@code grossGrams})
     * @param deductionWeight stones or impurities in {@code weightUnit} (also accepted as {@code deductionGrams})
     * @param weightUnit      GRAM (default), CASTELLANO, TOMIN, REAL, GRAIN or TROY_OUNCE
     * @param purityThousandths exact purity when it is not the karat's (for example 850); priced from the base
     * @param deductionPercent  discount as a percentage of the gross weight; replaces {@code deductionWeight}
     * @param priceReason       why {@code pricePerGram} is not the base's; required when it is not
     */
    record LineBody(String description, @NotNull UUID karatId,
                    @NotNull @Positive @JsonAlias("grossGrams") BigDecimal grossWeight,
                    @PositiveOrZero @JsonAlias("deductionGrams") BigDecimal deductionWeight,
                    @Positive BigDecimal pricePerGram, PurchaseLine.GoldType goldType, @Positive Integer pieces,
                    WeightUnit weightUnit, @jakarta.validation.constraints.Min(1) @jakarta.validation.constraints.Max(1000) Integer purityThousandths,
                    @PositiveOrZero @jakarta.validation.constraints.DecimalMax(value = "100", inclusive = false)
                    BigDecimal deductionPercent,
                    @jakarta.validation.constraints.Size(max = 200) String priceReason) {
    }

    record SellerUpdateBody(@NotBlank String name, String phone) {
    }

    record NextNumberBody(UUID branchId, @Positive long nextNumber) {
    }

    record PurchaseBody(@NotNull UUID idempotencyKey, UUID branchId, @NotNull SellerBody seller,
                        @NotEmpty List<@Valid LineBody> lines) {
    }

    record VoidBody(@NotBlank String reason) {
    }

    record OpenBody(UUID branchId, @NotNull @PositiveOrZero BigDecimal openingCash) {
    }

    record MovementBody(UUID branchId, @NotNull CashMovement.Type type, @NotNull @Positive BigDecimal amount,
                        @NotBlank String note) {
    }

    record CloseBody(UUID branchId, @NotNull @PositiveOrZero BigDecimal countedCash) {
    }

    /** Purchase use cases (cloud and station). OperatingPoint and ChangeLog come from each app. */
    @Configuration
    static class PurchaseUseCases {

        @Bean
        NumberingService numberingService(PurchasePorts.ReceiptNumbers numbers, PurchasePorts.PurchaseRepository purchases,
                                          co.posgomez.application.smelting.SmeltingService.SmeltingRepository lots,
                                          OperatingPoint operatingPoint,
                                          co.posgomez.application.gold.SettingsService settings, AuditLog audit,
                                          java.time.Clock clock) {
            return new NumberingService(numbers, purchases, lots, operatingPoint, settings, audit, clock);
        }

        @Bean
        ShiftService shiftService(PurchasePorts.ShiftRepository shifts, PurchasePorts.CashMovementRepository cash,
                                  OperatingPoint operatingPoint, AuditLog audit, ChangeLog changes, Clock clock) {
            return new ShiftService(shifts, cash, operatingPoint, audit, changes, clock);
        }

        @Bean
        PurchaseService purchaseService(PurchasePorts.SellerRepository sellers, PurchasePorts.PurchaseRepository purchases,
                                        PurchasePorts.CashMovementRepository cash, PurchasePorts.LedgerRepository ledger,
                                        PurchasePorts.ReceiptNumbers numbers, GoldPorts.KaratRepository karats,
                                        GoldPorts.BuyRateRepository rates, GoldPorts.QuoteRepository quotes,
                                        SettingsService settings, ShiftService shifts, OperatingPoint operatingPoint,
                                        AuditLog audit, ChangeLog changes, Clock clock) {
            return new PurchaseService(sellers, purchases, cash, ledger, numbers, karats, rates, quotes, settings, shifts,
                    operatingPoint, audit, changes, clock);
        }
    }
}
