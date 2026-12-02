package co.posgomez.persistence.purchase;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "purchases")
public class PurchaseEntity {

    @Id
    @Column(length = 36)
    String id;

    @Column(name = "idempotency_key", length = 36, nullable = false, unique = true)
    String idempotencyKey;

    @Column(name = "number", length = 20, nullable = false, unique = true)
    String number;

    @Column(name = "branch_id", length = 36, nullable = false)
    String branchId;

    @Column(name = "station_id", length = 36)
    String stationId;

    @Column(name = "shift_id", length = 36, nullable = false)
    String shiftId;

    @Column(name = "seller_id", length = 36, nullable = false)
    String sellerId;

    @Column(name = "exact_cents", nullable = false)
    long exactCents;

    @Column(name = "paid_cents", nullable = false)
    long paidCents;

    @Column(name = "rate_expired", nullable = false)
    boolean rateExpired;

    @Column(name = "status", length = 12, nullable = false)
    String status;

    @Column(name = "created_by", length = 36)
    String createdBy;

    @Column(name = "created_at_ms", nullable = false)
    long createdAtMs;

    @Column(name = "void_reason", length = 300)
    String voidReason;

    @Column(name = "voided_by", length = 36)
    String voidedBy;

    @Column(name = "voided_at_ms")
    Long voidedAtMs;

    protected PurchaseEntity() {
    }
}
