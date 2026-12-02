package co.posgomez.persistence.security;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "stations")
public class StationEntity {

    @Id
    @Column(length = 36)
    String id;

    @Column(name = "name", length = 120, nullable = false)
    String name;

    @Column(name = "branch_id", length = 36, nullable = false)
    String branchId;

    @Column(name = "prefix", length = 6, nullable = false, unique = true)
    String prefix;

    @Column(name = "secret_hash", length = 64, nullable = false)
    String secretHash;

    @Column(name = "revoked", nullable = false)
    boolean revoked;

    @Column(name = "registered_at_ms", nullable = false)
    long registeredAtMs;

    @Column(name = "last_sync_at_ms")
    Long lastSyncAtMs;

    protected StationEntity() {
    }
}
