package co.posgomez.persistence.security;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "audit_log")
public class AuditEntryEntity {

    @Id
    @Column(length = 36)
    String id;

    @Column(name = "occurred_at_ms", nullable = false)
    long occurredAtMs;

    @Column(name = "user_id", length = 36)
    String userId;

    @Column(name = "branch_id", length = 36)
    String branchId;

    @Column(name = "action", length = 40, nullable = false)
    String action;

    @Column(name = "entity", length = 40, nullable = false)
    String entity;

    @Column(name = "entity_id", length = 36)
    String entityId;

    @Column(name = "detail", length = 1000, nullable = false)
    String detail;

    protected AuditEntryEntity() {
    }
}
