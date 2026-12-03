package co.posgomez.persistence.purchase;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "sellers")
public class SellerEntity {

    @Id
    @Column(length = 36)
    String id;

    @Column(name = "document_type", length = 10, nullable = false)
    String documentType;

    @Column(name = "document_number", length = 20, nullable = false)
    String documentNumber;

    @Column(name = "name", length = 120, nullable = false)
    String name;

    @Column(name = "phone", length = 30, nullable = false)
    String phone;

    @Column(name = "data_consent", nullable = false)
    boolean dataConsent;

    @Column(name = "created_at_ms", nullable = false)
    long createdAtMs;

    @Column(name = "merged_into", length = 36)
    String mergedInto;

    protected SellerEntity() {
    }
}
