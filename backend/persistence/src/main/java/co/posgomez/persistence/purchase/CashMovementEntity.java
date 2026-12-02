package co.posgomez.persistence.purchase;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "cash_movements")
public class CashMovementEntity {

    @Id
    @Column(length = 36)
    String id;

    @Column(name = "shift_id", length = 36, nullable = false)
    String shiftId;

    @Column(name = "branch_id", length = 36, nullable = false)
    String branchId;

    @Column(name = "type", length = 30, nullable = false)
    String type;

    @Column(name = "amount_cents", nullable = false)
    long amountCents;

    @Column(name = "reference", length = 36)
    String reference;

    @Column(name = "note", length = 200, nullable = false)
    String note;

    @Column(name = "created_by", length = 36)
    String createdBy;

    @Column(name = "created_at_ms", nullable = false)
    long createdAtMs;

    protected CashMovementEntity() {
    }
}
