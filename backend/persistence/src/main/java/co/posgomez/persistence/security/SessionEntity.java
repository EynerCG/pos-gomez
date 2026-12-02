package co.posgomez.persistence.security;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "sessions")
public class SessionEntity {

    @Id
    @Column(length = 36)
    String id;

    @Column(name = "user_id", length = 36, nullable = false)
    String userId;

    @Column(name = "token_hash", length = 64, nullable = false, unique = true)
    String tokenHash;

    @Column(name = "created_at_ms", nullable = false)
    long createdAtMs;

    @Column(name = "expires_at_ms", nullable = false)
    long expiresAtMs;

    @Column(name = "revoked", nullable = false)
    boolean revoked;

    @Column(name = "replaced_by", length = 36)
    String replacedBy;

    protected SessionEntity() {
    }
}
