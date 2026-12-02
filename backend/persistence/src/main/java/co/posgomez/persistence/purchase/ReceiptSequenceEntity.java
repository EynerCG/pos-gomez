package co.posgomez.persistence.purchase;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "receipt_sequences")
public class ReceiptSequenceEntity {

    @Id
    @Column(length = 10)
    String prefix;

    @Column(name = "last_value", nullable = false)
    long lastValue;

    protected ReceiptSequenceEntity() {
    }
}
