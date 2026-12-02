package co.posgomez.application;

import java.util.UUID;

/**
 * Records that an entity changed so it is uploaded to the cloud (outbox, ADR-003).
 * On the station it writes to the outbox table in the same transaction; in the cloud it does nothing.
 */
public interface ChangeLog {

    enum Entity {
        SHIFT,
        SELLER,
        PURCHASE,
        CASH_MOVEMENT,
        LEDGER_MOVEMENT,
        SMELTING_LOT
    }

    void changed(Entity entity, UUID id);
}
