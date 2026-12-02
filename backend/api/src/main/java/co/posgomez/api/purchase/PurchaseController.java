package co.posgomez.api.purchase;

import co.posgomez.application.ChangeLog;
import co.posgomez.application.OperatingPoint;
import co.posgomez.application.cash.ShiftService;
import co.posgomez.application.gold.GoldPorts;
import co.posgomez.application.gold.SettingsService;
import co.posgomez.application.purchase.PurchasePorts;
import co.posgomez.application.purchase.PurchaseService;
import co.posgomez.application.security.AuditLog;
import co.posgomez.domain.cash.CashMovement;
import co.posgomez.domain.common.Money;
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

    PurchaseController(PurchaseService purchases, ShiftService shifts) {
        this.purchases = purchases;
        this.shifts = shifts;
    }

    // ---------- Sellers ----------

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
                .map(l -> new PurchaseService.LineData(l.description(), l.karatId(), l.grossGrams(), l.deductionGrams(),
                        l.pricePerGram()))
                .toList();
        return PurchaseViews.PurchaseView.of(purchases.register(who,
                new PurchaseService.Request(body.idempotencyKey(), body.branchId(), seller, lines)));
    }

    @GetMapping("/purchases")
    @Transactional(readOnly = true)
    List<PurchaseViews.PurchaseView> latest(Scope who, @RequestParam(required = false) UUID branchId,
                                            @RequestParam(defaultValue = "50") int limit) {
        return purchases.latest(who, branchId, limit).stream().map(PurchaseViews.PurchaseView::of).toList();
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

    @GetMapping("/shifts/current")
    @Transactional(readOnly = true)
    PurchaseViews.ShiftView current(Scope who, @RequestParam(required = false) UUID branchId) {
        return PurchaseViews.ShiftView.of(shifts.current(who, branchId));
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

    /** @param pricePerGram agreed price; empty to use the current rate */
    record LineBody(String description, @NotNull UUID karatId, @NotNull @Positive BigDecimal grossGrams,
                    @PositiveOrZero BigDecimal deductionGrams, @Positive BigDecimal pricePerGram) {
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
        ShiftService shiftService(PurchasePorts.ShiftRepository shifts, PurchasePorts.CashMovementRepository cash,
                                  OperatingPoint operatingPoint, AuditLog audit, ChangeLog changes, Clock clock) {
            return new ShiftService(shifts, cash, operatingPoint, audit, changes, clock);
        }

        @Bean
        PurchaseService purchaseService(PurchasePorts.SellerRepository sellers, PurchasePorts.PurchaseRepository purchases,
                                        PurchasePorts.CashMovementRepository cash, PurchasePorts.LedgerRepository ledger,
                                        PurchasePorts.ReceiptNumbers numbers, GoldPorts.KaratRepository karats,
                                        GoldPorts.BuyRateRepository rates, SettingsService settings, ShiftService shifts,
                                        OperatingPoint operatingPoint, AuditLog audit, ChangeLog changes, Clock clock) {
            return new PurchaseService(sellers, purchases, cash, ledger, numbers, karats, rates, settings, shifts,
                    operatingPoint, audit, changes, clock);
        }
    }
}
