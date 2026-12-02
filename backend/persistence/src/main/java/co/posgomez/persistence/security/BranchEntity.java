package co.posgomez.persistence.security;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "branches")
public class BranchEntity {

    @Id
    @Column(length = 36)
    String id;

    @Column(name = "name", length = 120, nullable = false)
    String name;

    @Column(name = "address", length = 200, nullable = false)
    String address;

    @Column(name = "active", nullable = false)
    boolean active;

    protected BranchEntity() {
    }
}
