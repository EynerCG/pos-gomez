package co.posgomez.domain.security;

import co.posgomez.domain.common.Ids;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Who changed what and when. Entries are only added; never edited or deleted.
 *
 * @param userId   null when the system made the change (for example, the initial setup)
 * @param branchId affected branch; null when the change is company-wide (for example, a rate)
 * @param detail   readable description of the change (in Spanish, shown to the owner)
 */
public record AuditEntry(UUID id, Instant occurredAt, UUID userId, UUID branchId, String action, String entity,
                         UUID entityId, String detail) {

    public AuditEntry {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(occurredAt, "occurredAt");
        Objects.requireNonNull(action, "action");
        Objects.requireNonNull(entity, "entity");
        detail = detail == null ? "" : detail;
    }

    public static AuditEntry of(Scope who, UUID branchId, String action, String entity, UUID entityId,
                                String detail, Instant now) {
        return new AuditEntry(Ids.next(), now, who == null ? null : who.userId(), branchId, action, entity, entityId,
                detail);
    }
}
