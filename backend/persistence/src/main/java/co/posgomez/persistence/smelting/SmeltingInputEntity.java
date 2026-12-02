package co.posgomez.persistence.smelting;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "smelting_lot_inputs")
public class SmeltingInputEntity {

    @Id
    @Column(name = "purchase_line_id", length = 36)
    String purchaseLineId;

    @Column(name = "lot_id", length = 36, nullable = false)
    String lotId;

    @Column(name = "purchase_id", length = 36, nullable = false)
    String purchaseId;

    @Column(name = "karat_id", length = 36, nullable = false)
    String karatId;

    @Column(name = "purity_thousandths", nullable = false)
    int purityThousandths;

    @Column(name = "net_mg", nullable = false)
    long netMg;

    @Column(name = "fine_mg", nullable = false)
    long fineMg;

    @Column(name = "cost_cents", nullable = false)
    long costCents;

    protected SmeltingInputEntity() {
    }
}
