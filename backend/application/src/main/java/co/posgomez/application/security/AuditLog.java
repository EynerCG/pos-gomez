package co.posgomez.application.security;

import co.posgomez.application.Page;
import co.posgomez.domain.security.AuditEntry;
import co.posgomez.domain.security.Permission;
import co.posgomez.domain.security.Scope;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

/** Records and queries the audit log. Used by every use case that changes data. */
public class AuditLog {

    private final SecurityPorts.AuditRepository repository;
    private final Clock clock;

    public AuditLog(SecurityPorts.AuditRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    public void record(Scope who, UUID branchId, String action, String entity, UUID entityId, String detail) {
        repository.record(AuditEntry.of(who, branchId, action, entity, entityId, detail, clock.instant()));
    }

    public List<AuditEntry> latest(Scope who, int limit) {
        return latest(who, 0, limit);
    }

    /** Newest first, a page at a time (up to 500 per page). */
    public List<AuditEntry> latest(Scope who, int page, int size) {
        who.require(Permission.VIEW_AUDIT);
        return repository.latest(Page.of(page, size, 500));
    }
}
