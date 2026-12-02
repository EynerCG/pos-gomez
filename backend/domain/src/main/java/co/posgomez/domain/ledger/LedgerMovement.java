package co.posgomez.domain.ledger;

import co.posgomez.domain.common.Grams;
import co.posgomez.domain.common.Ids;
import co.posgomez.domain.common.Purity;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Gold ledger (kardex de gramos): every operation that moves gold records one movement per karat.
 * Vault balances, daily totals and smelting losses are calculated from here. Movements are never edited:
 * a mistake is corrected with an opposite movement.
 *
 * @param documentId the purchase, contract or lot that caused it
 */
public record LedgerMovement(UUID id, UUID branchId, UUID karatId, Purity purity, Grams grossGrams, Grams fineGrams,
                             Direction direction, Type type, UUID documentId, Instant occurredAt) {

    public enum Direction {
        IN,
        OUT
    }

    public enum Type {
        PURCHASE,
        PURCHASE_VOID,
        /** Gold leaves the vault into a crucible lot. */
        SMELTING,
        /** A lot cancelled before smelting: its items go back to the vault. */
        SMELTING_CANCEL
    }

    public LedgerMovement {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(branchId, "branchId");
        Objects.requireNonNull(karatId, "karatId");
        Objects.requireNonNull(purity, "purity");
        Objects.requireNonNull(grossGrams, "grossGrams");
        Objects.requireNonNull(fineGrams, "fineGrams");
        Objects.requireNonNull(direction, "direction");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(documentId, "documentId");
        Objects.requireNonNull(occurredAt, "occurredAt");
    }

    public static LedgerMovement of(UUID branchId, UUID karatId, Purity purity, Grams gross, Grams fine,
                                    Direction direction, Type type, UUID documentId, Instant at) {
        return new LedgerMovement(Ids.next(), branchId, karatId, purity, gross, fine, direction, type, documentId, at);
    }
}
