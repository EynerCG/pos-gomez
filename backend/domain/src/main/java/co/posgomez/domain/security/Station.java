package co.posgomez.domain.security;

import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.common.Ids;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * A station (caja, a PC) authorized to work offline and sync with the cloud.
 *
 * @param prefix     unique letters that start this station's receipts (for example C01-000123),
 *                   so two offline stations never repeat a number
 * @param secretHash SHA-256 of the secret the station uses to identify itself when syncing
 */
public record Station(UUID id, String name, UUID branchId, String prefix, String secretHash, boolean revoked,
                      Instant registeredAt, Instant lastSyncAt) {

    public Station {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(branchId, "branchId");
        Objects.requireNonNull(secretHash, "secretHash");
        Objects.requireNonNull(registeredAt, "registeredAt");
        if (name == null || name.isBlank()) {
            throw new BusinessRuleException("La caja necesita un nombre");
        }
        name = name.strip();
        if (prefix == null || !prefix.matches("[A-Z0-9]{2,6}")) {
            throw new BusinessRuleException("El prefijo de la caja debe tener de 2 a 6 letras mayúsculas o números");
        }
    }

    public static Station create(String name, UUID branchId, String prefix, String secretHash, Instant now) {
        return new Station(Ids.next(), name, branchId, prefix, secretHash, false, now, null);
    }

    public Station revoke() {
        return new Station(id, name, branchId, prefix, secretHash, true, registeredAt, lastSyncAt);
    }

    public Station withSync(Instant now) {
        return new Station(id, name, branchId, prefix, secretHash, revoked, registeredAt, now);
    }
}
