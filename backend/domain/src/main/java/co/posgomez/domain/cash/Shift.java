package co.posgomez.domain.cash;

import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.common.Ids;
import co.posgomez.domain.common.Money;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Cash shift (turno) of a station, or of the web in a branch when {@code stationId} is null.
 * Opens with a cash float and closes with a cash count (arqueo): counted minus expected is the difference.
 *
 * @param expectedCash calculated on closing: opening + inflows − outflows
 * @param difference   counted − expected: negative means missing cash
 */
public record Shift(UUID id, UUID branchId, UUID stationId, Money openingCash, UUID openedBy, Instant openedAt,
                    Status status, Money expectedCash, Money countedCash, BigDecimal difference, UUID closedBy,
                    Instant closedAt) {

    public enum Status {
        OPEN,
        CLOSED
    }

    public Shift {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(branchId, "branchId");
        Objects.requireNonNull(openingCash, "openingCash");
        Objects.requireNonNull(openedAt, "openedAt");
        Objects.requireNonNull(status, "status");
    }

    public static Shift open(UUID branchId, UUID stationId, Money openingCash, UUID openedBy, Instant now) {
        return new Shift(Ids.next(), branchId, stationId, openingCash, openedBy, now, Status.OPEN, null, null, null,
                null, null);
    }

    public boolean isOpen() {
        return status == Status.OPEN;
    }

    public Shift close(Money expected, Money counted, UUID by, Instant at) {
        if (!isOpen()) {
            throw new BusinessRuleException("El turno ya está cerrado");
        }
        return new Shift(id, branchId, stationId, openingCash, openedBy, openedAt, Status.CLOSED, expected, counted,
                counted.amount().subtract(expected.amount()), by, at);
    }
}
