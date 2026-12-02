package co.posgomez.persistence.smelting;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "smelting_lots")
public class SmeltingLotEntity {

    @Id
    @Column(name = "id", length = 36)
    String id;

    @Column(name = "number", length = 20, nullable = false, unique = true)
    String number;

    @Column(name = "branch_id", length = 36, nullable = false)
    String branchId;

    @Column(name = "station_id", length = 36)
    String stationId;

    @Column(name = "status", length = 12, nullable = false)
    String status;

    @Column(name = "created_by", length = 36)
    String createdBy;

    @Column(name = "created_at_ms", nullable = false)
    long createdAtMs;

    @Column(name = "grain_mg")
    Long grainMg;

    @Column(name = "smelted_at_ms")
    Long smeltedAtMs;

    @Column(name = "assayed_thousandths")
    Integer assayedThousandths;

    @Column(name = "assay_source", length = 120)
    String assaySource;

    @Column(name = "buyer", length = 120)
    String buyer;

    @Column(name = "buyer_tax_id", length = 20)
    String buyerTaxId;

    @Column(name = "fine_settled_mg")
    Long fineSettledMg;

    @Column(name = "price_per_fine_cents")
    Long pricePerFineCents;

    @Column(name = "deductions_cents")
    Long deductionsCents;

    @Column(name = "received_cents")
    Long receivedCents;

    @Column(name = "sold_at_ms")
    Long soldAtMs;

    @Column(name = "sold_by", length = 36)
    String soldBy;

    @Column(name = "notes", length = 300, nullable = false)
    String notes;

    @Column(name = "cancel_reason", length = 300)
    String cancelReason;

    @Column(name = "cancelled_at_ms")
    Long cancelledAtMs;

    @Column(name = "cancelled_by", length = 36)
    String cancelledBy;

    protected SmeltingLotEntity() {
    }
}
