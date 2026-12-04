package co.posgomez.application.purchase;

import co.posgomez.application.Page;
import co.posgomez.application.ChangeLog;
import co.posgomez.application.NotFoundException;
import co.posgomez.application.OperatingPoint;
import co.posgomez.application.cash.ShiftService;
import co.posgomez.application.gold.GoldPorts;
import co.posgomez.application.gold.SettingsService;
import co.posgomez.application.security.AuditLog;
import co.posgomez.domain.cash.CashMovement;
import co.posgomez.domain.cash.Shift;
import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.common.Grams;
import co.posgomez.domain.common.Money;
import co.posgomez.domain.gold.PurityPricing;
import co.posgomez.domain.common.Purity;
import co.posgomez.domain.gold.BuyRate;
import co.posgomez.domain.gold.ReferenceQuote;
import co.posgomez.domain.gold.Karat;
import co.posgomez.domain.gold.Settings;
import co.posgomez.domain.common.WeightUnit;
import co.posgomez.domain.gold.WeightEquivalences;
import co.posgomez.domain.ledger.LedgerMovement;
import co.posgomez.domain.purchase.Purchase;
import co.posgomez.domain.purchase.PriceOrigin;
import co.posgomez.domain.purchase.PurchaseLine;
import co.posgomez.domain.purchase.Seller;
import co.posgomez.domain.security.Permission;
import co.posgomez.domain.security.Scope;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gold purchases (milestone 4): basic seller, lines with weights and frozen prices, cash payment from the open
 * shift, ledger inflow and receipt. Voiding is only for the owner and reverses the cash and the ledger.
 */
public class PurchaseService {

    private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);

    private final PurchasePorts.SellerRepository sellers;
    private final PurchasePorts.PurchaseRepository purchases;
    private final PurchasePorts.CashMovementRepository cash;
    private final PurchasePorts.LedgerRepository ledger;
    private final PurchasePorts.ReceiptNumbers receiptNumbers;
    private final GoldPorts.KaratRepository karats;
    private final GoldPorts.BuyRateRepository rates;
    private final GoldPorts.QuoteRepository quotes;
    private final SettingsService settings;
    private final ShiftService shifts;
    private final OperatingPoint operatingPoint;
    private final AuditLog audit;
    private final ChangeLog changes;
    private final Clock clock;

    public PurchaseService(PurchasePorts.SellerRepository sellers, PurchasePorts.PurchaseRepository purchases,
                           PurchasePorts.CashMovementRepository cash, PurchasePorts.LedgerRepository ledger,
                           PurchasePorts.ReceiptNumbers receiptNumbers, GoldPorts.KaratRepository karats,
                           GoldPorts.BuyRateRepository rates, SettingsService settings, ShiftService shifts,
                           OperatingPoint operatingPoint, AuditLog audit, ChangeLog changes, Clock clock) {
        this(sellers, purchases, cash, ledger, receiptNumbers, karats, rates, null, settings, shifts, operatingPoint,
                audit, changes, clock);
    }

    /** @param quotes to freeze the quote each base came from in the line; null to leave it out */
    public PurchaseService(PurchasePorts.SellerRepository sellers, PurchasePorts.PurchaseRepository purchases,
                           PurchasePorts.CashMovementRepository cash, PurchasePorts.LedgerRepository ledger,
                           PurchasePorts.ReceiptNumbers receiptNumbers, GoldPorts.KaratRepository karats,
                           GoldPorts.BuyRateRepository rates, GoldPorts.QuoteRepository quotes, SettingsService settings,
                           ShiftService shifts, OperatingPoint operatingPoint, AuditLog audit, ChangeLog changes,
                           Clock clock) {
        this.quotes = quotes;
        this.sellers = sellers;
        this.purchases = purchases;
        this.cash = cash;
        this.ledger = ledger;
        this.receiptNumbers = receiptNumbers;
        this.karats = karats;
        this.rates = rates;
        this.settings = settings;
        this.shifts = shifts;
        this.operatingPoint = operatingPoint;
        this.audit = audit;
        this.changes = changes;
        this.clock = clock;
    }

    /** Seller data: an existing one ({@code sellerId}) or a new one (the rest of the fields). */
    public record SellerData(UUID sellerId, Seller.DocumentType documentType, String documentNumber, String name,
                             String phone, boolean dataConsent) {
    }

    /**
     * @param pricePerGram agreed price; null to use the current rate
     * @param goldType     null for loose gold, the usual case
     * @param pieces       only for jewelry; null otherwise
     */
    /**
     * @param grossWeight     weight on the scale, in {@code weightUnit}
     * @param deductionWeight stones or impurities, in {@code weightUnit}; null for none
     * @param pricePerGram    agreed price, always per gram; null to use the rate
     * @param weightUnit      grams when null; castellanos, tomines, reales or troy ounces are converted to grams with
     *                        the equivalences in the settings
     */
    /**
     * @param priceReason       why {@code pricePerGram} is not the base's price; required when it is not
     * @param purityThousandths purity of this gold when it is not exactly the karat's (for example 850 from an
     *                          assay); null = the karat's purity. Its price comes from the base by purity.
     * @param deductionPercent  discount as a percentage of the gross weight (0 to less than 100); when given it
     *                          replaces {@code deductionWeight}
     */
    public record LineData(String description, UUID karatId, BigDecimal grossWeight, BigDecimal deductionWeight,
                           BigDecimal pricePerGram, PurchaseLine.GoldType goldType, Integer pieces,
                           WeightUnit weightUnit, Integer purityThousandths, BigDecimal deductionPercent,
                           String priceReason) {

        public LineData(String description, UUID karatId, BigDecimal grossWeight, BigDecimal deductionWeight,
                        BigDecimal pricePerGram, PurchaseLine.GoldType goldType, Integer pieces, WeightUnit weightUnit,
                        Integer purityThousandths, BigDecimal deductionPercent) {
            this(description, karatId, grossWeight, deductionWeight, pricePerGram, goldType, pieces, weightUnit,
                    purityThousandths, deductionPercent, null);
        }

        public LineData(String description, UUID karatId, BigDecimal grossWeight, BigDecimal deductionWeight,
                        BigDecimal pricePerGram, PurchaseLine.GoldType goldType, Integer pieces, WeightUnit weightUnit,
                        Integer purityThousandths) {
            this(description, karatId, grossWeight, deductionWeight, pricePerGram, goldType, pieces, weightUnit,
                    purityThousandths, null);
        }

        public LineData(String description, UUID karatId, BigDecimal grossWeight, BigDecimal deductionWeight,
                        BigDecimal pricePerGram, PurchaseLine.GoldType goldType, Integer pieces, WeightUnit weightUnit) {
            this(description, karatId, grossWeight, deductionWeight, pricePerGram, goldType, pieces, weightUnit, null);
        }

        public LineData(String description, UUID karatId, BigDecimal grossGrams, BigDecimal deductionGrams,
                        BigDecimal pricePerGram) {
            this(description, karatId, grossGrams, deductionGrams, pricePerGram, null, null, null);
        }

        public LineData(String description, UUID karatId, BigDecimal grossGrams, BigDecimal deductionGrams,
                        BigDecimal pricePerGram, PurchaseLine.GoldType goldType, Integer pieces) {
            this(description, karatId, grossGrams, deductionGrams, pricePerGram, goldType, pieces, null);
        }
    }

    public record Request(UUID idempotencyKey, UUID branchId, SellerData seller, List<LineData> lines) {
    }

    // ---------- Sellers ----------

    public Optional<Seller> findSeller(Scope who, Seller.DocumentType type, String number) {
        who.require(Permission.OPERATE);
        return sellers.byDocument(type, Seller.normalize(number)).map(this::active);
    }

    /** Follows merges to the seller in use today. */
    private Seller active(Seller seller) {
        Seller current = seller;
        for (int i = 0; current.isMerged() && i < 10; i++) {
            current = sellers.byId(current.mergedInto()).orElseThrow(() -> new NotFoundException("No existe el vendedor"));
        }
        return current;
    }

    /**
     * Merges a duplicate seller into the one that stays (only the owner): the purchases of the duplicate move to
     * the survivor, and the duplicate is kept but is no longer found. Typical case: two stations without internet
     * registered the same person, or a document number was typed wrong.
     */
    public Seller mergeSellers(Scope who, UUID survivorId, UUID duplicateId) {
        who.require(Permission.MANAGE_SYSTEM);
        if (survivorId.equals(duplicateId)) {
            throw new BusinessRuleException("Elige dos vendedores distintos para unir");
        }
        Seller survivor = sellers.byId(survivorId).orElseThrow(() -> new NotFoundException("No existe el vendedor"));
        Seller duplicate = sellers.byId(duplicateId).orElseThrow(() -> new NotFoundException("No existe el vendedor"));
        Seller merged = duplicate.mergedInto(survivor);
        sellers.save(merged);
        changes.changed(ChangeLog.Entity.SELLER, merged.id(), null);
        int moved = 0;
        for (Purchase p : purchases.bySeller(duplicate.id())) {
            Purchase moved1 = p.withSeller(survivor.id());
            purchases.save(moved1);
            changes.changed(ChangeLog.Entity.PURCHASE, moved1.id(), moved1.branchId());
            moved++;
        }
        audit.record(who, null, "MERGE_SELLERS", "seller", survivor.id(), duplicate.documentType() + " "
                + duplicate.documentNumber() + " (" + duplicate.name() + ") unido a " + survivor.documentType() + " "
                + survivor.documentNumber() + " (" + survivor.name() + "); " + moved + " compras movidas");
        return survivor;
    }

    /** By name or document, for the counter search box. */
    public List<Seller> searchSellers(Scope who, String text, int limit) {
        return searchSellers(who, text, 0, limit);
    }

    /** A page at a time (up to 100 per page). */
    public List<Seller> searchSellers(Scope who, String text, int page, int size) {
        who.require(Permission.OPERATE);
        if (text == null || text.strip().length() < 2) {
            throw new BusinessRuleException("Escribe al menos 2 letras o números para buscar");
        }
        return sellers.search(text.strip(), Page.of(page, size, 100));
    }

    /** Corrects the name or phone of a seller (the document does not change). */
    public Seller updateSeller(Scope who, UUID sellerId, String name, String phone) {
        who.require(Permission.OPERATE);
        Seller current = sellers.byId(sellerId).orElseThrow(() -> new NotFoundException("No existe el vendedor"));
        Seller updated = current.withContact(name, phone);
        sellers.save(updated);
        changes.changed(ChangeLog.Entity.SELLER, updated.id(), null);
        audit.record(who, null, "UPDATE_SELLER", "seller", updated.id(), current.name() + " → " + updated.name()
                + ", celular " + current.phone() + " → " + updated.phone());
        return updated;
    }

    // ---------- Purchase ----------

    public Purchase register(Scope who, Request request) {
        who.require(Permission.OPERATE);
        if (request.idempotencyKey() == null) {
            throw new BusinessRuleException("La compra necesita una clave de idempotencia");
        }
        Optional<Purchase> repeated = purchases.byIdempotencyKey(request.idempotencyKey());
        if (repeated.isPresent()) {
            return repeated.get();
        }
        Instant now = clock.instant();
        OperatingPoint.Location where = operatingPoint.locate(who, request.branchId());
        Shift shift = shifts.requireOpen(who, request.branchId());
        Settings current = settings.get();
        Seller seller = resolveSeller(who, request.seller(), now);

        if (request.lines() == null || request.lines().isEmpty()) {
            throw new BusinessRuleException("La compra necesita al menos una línea");
        }
        boolean rateExpired = false;
        List<PurchaseLine> lines = new ArrayList<>();
        for (LineData data : request.lines()) {
            Karat karat = karats.byId(data.karatId()).filter(Karat::active)
                    .orElseThrow(() -> new BusinessRuleException("La ley no existe o está inactiva"));
            BuyRate rate = rates.current(karat.id())
                    .orElseThrow(() -> new BusinessRuleException("La ley " + karat.code() + " no tiene base"));
            if (rate.age(now).compareTo(current.maxRateAge()) > 0) {
                rateExpired = true;
            }
            Purity purity = karat.purity();
            String code = karat.code();
            Money ratePrice = rate.price();
            if (data.purityThousandths() != null && data.purityThousandths() != karat.purity().thousandths()) {
                // A purity between karats (an assay, 20K): priced from the whole base, recorded as its number.
                purity = new Purity(data.purityThousandths());
                code = String.valueOf(purity.thousandths());
                List<PurityPricing.Point> base = new ArrayList<>();
                for (Karat k : karats.all()) {
                    Optional<BuyRate> r = k.active() ? rates.current(k.id()) : Optional.empty();
                    if (r.isPresent()) {
                        base.add(new PurityPricing.Point(k.purity(), r.get().price()));
                        if (r.get().age(now).compareTo(current.maxRateAge()) > 0) {
                            rateExpired = true;
                        }
                    }
                }
                ratePrice = current.rateRounding().apply(PurityPricing.priceFor(purity, base));
            }
            Money agreed = data.pricePerGram() == null ? ratePrice : Money.cop(data.pricePerGram());
            WeightUnit unit = data.weightUnit() == null ? WeightUnit.GRAM : data.weightUnit();
            WeightEquivalences weights = current.weights();
            Grams gross = weights.toGrams(data.grossWeight(), unit);
            BigDecimal deduction;
            if (data.deductionPercent() != null) {
                BigDecimal percent = data.deductionPercent();
                if (percent.signum() < 0 || percent.compareTo(ONE_HUNDRED) >= 0) {
                    throw new BusinessRuleException("El descuento debe ser un porcentaje entre 0 y menos de 100");
                }
                deduction = gross.value().multiply(percent).divide(ONE_HUNDRED, 3, RoundingMode.HALF_UP);
            } else {
                deduction = data.deductionWeight() == null ? null
                        : weights.toGrams(data.deductionWeight(), unit).value();
            }
            PurchaseLine line = PurchaseLine.create(data.description(), data.goldType(), data.pieces(), karat.id(),
                    code, purity, gross, deduction, ratePrice, agreed, unit, weights.gramsPer(unit));
            requireAdjustmentAllowed(who, line, current);
            if (line.priceAdjusted() && (data.priceReason() == null || data.priceReason().isBlank())) {
                throw new BusinessRuleException("Escribe por qué el precio por gramo no es el de la base");
            }
            lines.add(line.withOrigin(origin(rate, line.priceAdjusted() ? data.priceReason() : null,
                    line.priceAdjusted() ? who.userId() : null)));
        }
        if (rateExpired) {
            // An expired rate may be far from the market: only the owner authorizes buying with it.
            who.require(Permission.AUTHORIZE_EXCEPTIONS);
        }

        String series = ReceiptSeries.of(where.prefix(), current.yearlyNumbering(), clock);
        String number = ReceiptSeries.number(series, receiptNumbers.next(series));
        Purchase purchase = Purchase.create(request.idempotencyKey(), number, where.branchId(), where.stationId(),
                shift.id(), seller.id(), lines, current.totalRounding(), rateExpired, who.userId(), now);
        CashMovement.requireCashFor(shift, cash.byShift(shift.id()), purchase.paid());

        purchases.save(purchase);
        changes.changed(ChangeLog.Entity.PURCHASE, purchase.id(), purchase.branchId());
        CashMovement payment = CashMovement.of(shift, CashMovement.Type.PURCHASE_PAYMENT, purchase.paid(), purchase.id(),
                purchase.number(), who.userId(), now);
        cash.save(payment);
        changes.changed(ChangeLog.Entity.CASH_MOVEMENT, payment.id(), payment.branchId());
        for (PurchaseLine line : lines) {
            recordLedger(purchase, line, LedgerMovement.Direction.IN, LedgerMovement.Type.PURCHASE, now);
        }
        audit.record(who, purchase.branchId(), "REGISTER_PURCHASE", "purchase", purchase.id(), purchase.number()
                + ": pagado $" + purchase.paid().amount() + " (exacto $" + purchase.total().exact().amount() + ")"
                + (rateExpired ? ", con base vencida autorizada" : ""));
        return purchase;
    }

    private Seller resolveSeller(Scope who, SellerData data, Instant now) {
        if (data == null) {
            throw new BusinessRuleException("La compra necesita un vendedor");
        }
        if (data.sellerId() != null) {
            return active(sellers.byId(data.sellerId()).orElseThrow(() -> new NotFoundException("No existe el vendedor")));
        }
        if (data.documentType() == null) {
            throw new BusinessRuleException("Indica el tipo de documento del vendedor");
        }
        Optional<Seller> existing = sellers.byDocument(data.documentType(), Seller.normalize(data.documentNumber()));
        if (existing.isPresent()) {
            return active(existing.get());
        }
        if (!data.dataConsent()) {
            throw new BusinessRuleException("El vendedor debe autorizar el tratamiento de sus datos (Ley 1581)");
        }
        Seller seller = Seller.create(data.documentType(), data.documentNumber(), data.name(), data.phone(), true, now);
        sellers.save(seller);
        changes.changed(ChangeLog.Entity.SELLER, seller.id(), null);
        audit.record(who, null, "CREATE_SELLER", "seller", seller.id(), seller.documentType() + " " + seller.documentNumber());
        return seller;
    }

    private PriceOrigin origin(BuyRate rate, String reason, UUID adjustedBy) {
        Optional<ReferenceQuote> quote = quotes == null || rate.quoteId() == null ? Optional.empty()
                : quotes.byId(rate.quoteId());
        return new PriceOrigin(rate.id(), rate.source(), rate.quoteId(),
                quote.map(ReferenceQuote::fineGramPrice).orElse(null), quote.map(ReferenceQuote::trm).orElse(null),
                rate.margin(), reason, adjustedBy);
    }

    /** Within the configured percentage an admin may adjust; beyond it only the owner. */
    private static void requireAdjustmentAllowed(Scope who, PurchaseLine line, Settings settings) {
        BigDecimal adjustment = line.adjustmentPercent();
        if (adjustment.signum() == 0) {
            return;
        }
        who.require(Permission.ADJUST_PRICE_IN_RANGE);
        if (adjustment.compareTo(settings.maxAdjustment()) > 0) {
            who.require(Permission.AUTHORIZE_EXCEPTIONS);
        }
    }

    private void recordLedger(Purchase purchase, PurchaseLine line, LedgerMovement.Direction direction,
                              LedgerMovement.Type type, Instant at) {
        LedgerMovement movement = LedgerMovement.of(purchase.branchId(), line.karatId(), line.purity(), line.netGrams(),
                line.fineGrams(), direction, type, purchase.id(), at);
        ledger.save(movement);
        changes.changed(ChangeLog.Entity.LEDGER_MOVEMENT, movement.id(), movement.branchId());
    }

    // ---------- Void ----------

    /** Only the owner. The cash goes back to the current open shift and the gold leaves the ledger. */
    public Purchase voidPurchase(Scope who, UUID purchaseId, String reason) {
        who.require(Permission.AUTHORIZE_EXCEPTIONS);
        Purchase purchase = get(who, purchaseId);
        Instant now = clock.instant();
        if (purchases.anyLineInLot(purchase.id())) {
            throw new BusinessRuleException("La compra " + purchase.number() + " ya está en un lote de fundición: no se puede anular");
        }
        Purchase voided = purchase.voided(reason, who.userId(), now);
        Shift shift = shifts.requireOpen(who, purchase.branchId());
        purchases.save(voided);
        changes.changed(ChangeLog.Entity.PURCHASE, voided.id(), voided.branchId());
        CashMovement back = CashMovement.of(shift, CashMovement.Type.PURCHASE_VOID_RETURN, purchase.paid(), purchase.id(),
                "Anulación " + purchase.number(), who.userId(), now);
        cash.save(back);
        changes.changed(ChangeLog.Entity.CASH_MOVEMENT, back.id(), back.branchId());
        for (PurchaseLine line : purchase.lines()) {
            recordLedger(purchase, line, LedgerMovement.Direction.OUT, LedgerMovement.Type.PURCHASE_VOID, now);
        }
        audit.record(who, purchase.branchId(), "VOID_PURCHASE", "purchase", purchase.id(), purchase.number() + ": "
                + voided.voidReason());
        return voided;
    }

    // ---------- Queries ----------

    public Purchase get(Scope who, UUID id) {
        Purchase purchase = purchases.byId(id).orElseThrow(() -> new NotFoundException("No existe la compra"));
        who.requireBranch(purchase.branchId());
        return purchase;
    }

    /** @param branchId null: the owner sees every branch, an admin always only theirs */
    public List<Purchase> latest(Scope who, UUID branchId, int limit) {
        return latest(who, branchId, 0, limit);
    }

    /** Newest first, a page at a time (up to 500 per page). */
    public List<Purchase> latest(Scope who, UUID branchId, int page, int size) {
        UUID branch = who.allBranches() ? branchId : who.branchId().orElseThrow();
        if (branch != null) {
            who.requireBranch(branch);
        }
        return purchases.latest(branch, Page.of(page, size, 500));
    }

    /** Everything the receipt shows (80 mm or A4): the purchase, the seller and the company data. */
    public Receipt receipt(Scope who, UUID id) {
        Purchase purchase = get(who, id);
        Seller seller = sellers.byId(purchase.sellerId()).orElseThrow(() -> new NotFoundException("No existe el vendedor"));
        Settings current = settings.get();
        return new Receipt(purchase, seller, current.company(), current.weights());
    }

    /** @param weights to show each weight also in castellanos and tomines */
    public record Receipt(Purchase purchase, Seller seller, Settings.CompanyInfo company, WeightEquivalences weights) {
    }

    /** Gold in the vault: ledger balance per branch and karat. */
    public List<PurchasePorts.Balance> vault(Scope who, UUID branchId) {
        UUID branch = who.allBranches() ? branchId : who.branchId().orElseThrow();
        if (branch != null) {
            who.requireBranch(branch);
        }
        return ledger.balances(branch);
    }
}
