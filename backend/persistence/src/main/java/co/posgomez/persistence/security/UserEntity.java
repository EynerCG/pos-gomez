package co.posgomez.persistence.security;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "users")
public class UserEntity {

    @Id
    @Column(length = 36)
    String id;

    @Column(name = "username", length = 40, nullable = false, unique = true)
    String username;

    @Column(name = "name", length = 120, nullable = false)
    String name;

    @Column(name = "password_hash", length = 200, nullable = false)
    String passwordHash;

    @Column(name = "role", length = 20, nullable = false)
    String role;

    @Column(name = "branch_id", length = 36)
    String branchId;

    @Column(name = "active", nullable = false)
    boolean active;

    @Column(name = "failed_attempts", nullable = false)
    int failedAttempts;

    @Column(name = "locked_until_ms")
    Long lockedUntilMs;

    @Column(name = "updated_at_ms", nullable = false)
    long updatedAtMs;

    protected UserEntity() {
    }
}
