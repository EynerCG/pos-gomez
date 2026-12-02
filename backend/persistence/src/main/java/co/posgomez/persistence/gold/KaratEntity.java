package co.posgomez.persistence.gold;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "karats")
public class KaratEntity {

    @Id
    @Column(length = 36)
    String id;

    @Column(name = "code", length = 10, nullable = false, unique = true)
    String code;

    @Column(name = "name", length = 60, nullable = false)
    String name;

    @Column(name = "purity_thousandths", nullable = false)
    int purityThousandths;

    @Column(name = "active", nullable = false)
    boolean active;

    @Column(name = "sort_order", nullable = false)
    int sortOrder;

    protected KaratEntity() {
    }
}
