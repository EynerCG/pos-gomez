package co.posgomez.persistence.purchase;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "purchase_lines")
public class PurchaseLineEntity {

    @Id
    @Column(length = 36)
    String id;

    @Column(name = "purchase_id", length = 36, nullable = false)
    String purchaseId;

    @Column(name = "position", nullable = false)
    int position;

    @Column(name = "description", length = 120, nullable = false)
    String description;

    @Column(name = "karat_id", length = 36, nullable = false)
    String karatId;

    @Column(name = "karat_code", length = 10, nullable = false)
    String karatCode;

    @Column(name = "purity_thousandths", nullable = false)
    int purityThousandths;

    @Column(name = "gross_mg", nullable = false)
    long grossMg;

    @Column(name = "deduction_mg", nullable = false)
    long deductionMg;

    @Column(name = "rate_price_cents", nullable = false)
    long ratePriceCents;

    @Column(name = "price_cents", nullable = false)
    long priceCents;

    @Column(name = "gold_type", length = 10, nullable = false)
    String goldType;

    @Column(name = "pieces")
    Integer pieces;

    @Column(name = "weight_unit", nullable = false, length = 12)
    String weightUnit;

    /** Milligrams in one weight unit when buying (0 for the troy ounce, which is exact and not stored). */
    @Column(name = "unit_mg", nullable = false)
    int unitMg;

    @Column(name = "lot_id", length = 36)
    String lotId;

    // Where the price came from (null before it was recorded).
    @Column(name = "rate_id", length = 36)
    String rateId;

    @Column(name = "rate_source", length = 60)
    String rateSource;

    @Column(name = "quote_id", length = 36)
    String quoteId;

    @Column(name = "quote_fine_cents")
    Long quoteFineCents;

    @Column(name = "quote_trm_milli")
    Long quoteTrmMilli;

    @Column(name = "rate_margin_hundredths")
    Integer rateMarginHundredths;

    @Column(name = "price_reason", length = 200)
    String priceReason;

    @Column(name = "price_adjusted_by", length = 36)
    String priceAdjustedBy;

    protected PurchaseLineEntity() {
    }
}
