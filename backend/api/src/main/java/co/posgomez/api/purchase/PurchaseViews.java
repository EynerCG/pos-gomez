package co.posgomez.api.purchase;

import co.posgomez.api.gold.GoldViews;
import co.posgomez.application.cash.ShiftService;
import co.posgomez.application.purchase.PurchasePorts;
import co.posgomez.application.purchase.PurchaseService;
import co.posgomez.domain.cash.CashMovement;
import co.posgomez.domain.cash.Shift;
import co.posgomez.domain.purchase.Purchase;
import co.posgomez.domain.purchase.PurchaseLine;
import co.posgomez.domain.purchase.Seller;
import co.posgomez.domain.common.WeightUnit;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/** JSON shapes of purchases, shifts and the vault. Weights in grams with 3 decimals, money with 2. */
public final class PurchaseViews {

    private PurchaseViews() {
    }

    public record LineView(UUID id, String description, PurchaseLine.GoldType goldType, Integer pieces, UUID karatId,
                           String karatCode, int purityThousandths,
                           BigDecimal grossGrams, BigDecimal deductionGrams, BigDecimal netGrams, BigDecimal fineGrams,
                           BigDecimal ratePricePerGram, BigDecimal pricePerGram, BigDecimal value,
                           WeightUnit weightUnit, BigDecimal grossInUnit, BigDecimal unitGrams, OriginView origin) {
        public static LineView of(PurchaseLine l) {
            return new LineView(l.id(), l.description(), l.goldType(), l.pieces(), l.karatId(), l.karatCode(),
                    l.purity().thousandths(),
                    l.grossGrams().value(), l.deductionGrams(), l.netGrams().value(), l.fineGrams().value(),
                    l.ratePricePerGram().amount(), l.pricePerGram().amount(), l.value().amount(),
                    l.weightUnit(), l.grossInUnit(), l.unitGrams(), OriginView.of(l.origin()));
        }
    }

    /** Base the price came from; null in purchases made before it was recorded. */
    public record OriginView(UUID rateId, String rateSource, UUID quoteId, BigDecimal quoteFineGramPrice,
                             BigDecimal quoteTrm, BigDecimal margin, boolean manual, String adjustmentReason,
                             UUID adjustedBy) {
        static OriginView of(co.posgomez.domain.purchase.PriceOrigin o) {
            return o == null ? null : new OriginView(o.rateId(), o.rateSource(), o.quoteId(),
                    o.quoteFineGramPrice() == null ? null : o.quoteFineGramPrice().amount(), o.quoteTrm(), o.margin(),
                    o.manual(), o.adjustmentReason(), o.adjustedBy());
        }
    }

    public record PurchaseView(UUID id, String number, UUID branchId, UUID stationId, UUID shiftId, UUID sellerId,
                               Purchase.Status status, GoldViews.PriceView total, boolean rateExpired,
                               List<LineView> lines, Instant createdAt, String voidReason, Instant voidedAt) {
        public static PurchaseView of(Purchase p) {
            return new PurchaseView(p.id(), p.number(), p.branchId(), p.stationId(), p.shiftId(), p.sellerId(), p.status(),
                    GoldViews.PriceView.of(p.total()), p.rateExpired(), p.lines().stream().map(LineView::of).toList(),
                    p.createdAt(), p.voidReason(), p.voidedAt());
        }
    }

    /** @param mergedInto seller that replaced this one; null for an active seller */
    public record SellerView(UUID id, Seller.DocumentType documentType, String documentNumber, String name, String phone,
                             UUID mergedInto) {
        public static SellerView of(Seller s) {
            return new SellerView(s.id(), s.documentType(), s.documentNumber(), s.name(), s.phone(), s.mergedInto());
        }
    }

    public record CompanyView(String name, String taxId, String address, String phone) {
    }

    /**
     * Everything the 80 mm or A4 receipt prints.
     *
     * @param netWeights net weight of each line in castellanos and tomines ("1 castellano 3 tomines"), same order
     */
    public record ReceiptView(PurchaseView purchase, SellerView seller, CompanyView company, List<String> netWeights) {
        public static ReceiptView of(PurchaseService.Receipt r) {
            return new ReceiptView(PurchaseView.of(r.purchase()), SellerView.of(r.seller()),
                    new CompanyView(r.company().name(), r.company().taxId(), r.company().address(), r.company().phone()),
                    r.purchase().lines().stream().map(l -> r.weights().breakdown(l.netGrams()).text()).toList());
        }
    }

    /**
     * @param purchaseNumber number of the purchase paid or returned (WEB-000004); null for other movements
     * @param sellerName     who sold that purchase; null for other movements
     */
    public record CashMovementView(UUID id, CashMovement.Type type, BigDecimal amount, UUID reference, String note,
                                   Instant createdAt, String purchaseNumber, String sellerName) {
        public static CashMovementView of(CashMovement m) {
            return of(m, null);
        }

        public static CashMovementView of(CashMovement m, PurchaseRef ref) {
            return new CashMovementView(m.id(), m.type(), m.amount().amount(), m.reference(), m.note(), m.createdAt(),
                    ref == null ? null : ref.number(), ref == null ? null : ref.sellerName());
        }
    }

    /** What the cash movements of a purchase show about it. */
    public record PurchaseRef(String number, String sellerName) {
    }

    public record ShiftView(UUID id, UUID branchId, UUID stationId, Shift.Status status, BigDecimal openingCash,
                            Instant openedAt, BigDecimal expectedCash, BigDecimal countedCash, BigDecimal difference,
                            Instant closedAt, List<CashMovementView> movements) {
        public static ShiftView of(ShiftService.Summary s) {
            return of(s, reference -> null);
        }

        /** @param purchases the purchase behind a movement's reference, or null when there is none */
        public static ShiftView of(ShiftService.Summary s, Function<UUID, PurchaseRef> purchases) {
            Shift shift = s.shift();
            return new ShiftView(shift.id(), shift.branchId(), shift.stationId(), shift.status(),
                    shift.openingCash().amount(), shift.openedAt(), s.expectedCash().amount(),
                    shift.countedCash() == null ? null : shift.countedCash().amount(), shift.difference(),
                    shift.closedAt(), s.movements().stream()
                    .map(m -> CashMovementView.of(m, m.reference() == null ? null : purchases.apply(m.reference())))
                    .toList());
        }
    }

    public record BalanceView(UUID branchId, UUID karatId, BigDecimal grams, BigDecimal fineGrams) {
        public static BalanceView of(PurchasePorts.Balance b) {
            return new BalanceView(b.branchId(), b.karatId(), b.grams(), b.fineGrams());
        }
    }
}
