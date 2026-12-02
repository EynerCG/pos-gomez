package co.posgomez.local.station;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "outbox")
public class OutboxEntity {

    @Id
    @Column(length = 36)
    String id;

    @Column(name = "entity", length = 20, nullable = false)
    String entity;

    @Column(name = "entity_id", length = 36, nullable = false)
    String entityId;

    @Column(name = "created_at_ms", nullable = false)
    long createdAtMs;

    @Column(name = "sent_at_ms")
    Long sentAtMs;

    @Column(name = "attempts", nullable = false)
    int attempts;

    @Column(name = "last_error", length = 500)
    String lastError;

    protected OutboxEntity() {
    }
}
