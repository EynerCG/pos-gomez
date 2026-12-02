package co.posgomez.persistence.purchase;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "ledger_movements")
public class LedgerMovementEntity {

    @Id
    @Column(length = 36)
    String id;

    @Column(name = "branch_id", length = 36, nullable = false)
    String branchId;

    @Column(name = "karat_id", length = 36, nullable = false)
    String karatId;

    @Column(name = "purity_thousandths", nullable = false)
    int purityThousandths;

    @Column(name = "gross_mg", nullable = false)
    long grossMg;

    @Column(name = "fine_mg", nullable = false)
    long fineMg;

    @Column(name = "direction", length = 3, nullable = false)
    String direction;

    @Column(name = "type", length = 20, nullable = false)
    String type;

    @Column(name = "document_id", length = 36, nullable = false)
    String documentId;

    @Column(name = "occurred_at_ms", nullable = false)
    long occurredAtMs;

    protected LedgerMovementEntity() {
    }
}
