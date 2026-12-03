package co.posgomez.domain.purchase;

import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.common.Ids;
import co.posgomez.domain.common.Money;
import co.posgomez.domain.gold.Price;
import co.posgomez.domain.gold.Rounding;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Purchase of gold from a seller, paid in cash from the open shift (decision of 2026-12-02: cash only in phase 1).
 *
 * @param idempotencyKey created by whoever starts the purchase; retries with the same key do not duplicate it
 * @param number         receipt number: station prefix + sequence (for example C1-000123)
 * @param stationId      null when bought from the cloud (web)
 * @param total          exact sum of the lines and the amount paid after the total rounding
 * @param rateExpired    some rate was older than allowed and the purchase was authorized anyway
 */
public record Purchase(UUID id, UUID idempotencyKey, String number, UUID branchId, UUID stationId, UUID shiftId,
                       UUID sellerId, List<PurchaseLine> lines, Price total, boolean rateExpired, Status status,
                       UUID createdBy, Instant createdAt, String voidReason, UUID voidedBy, Instant voidedAt) {

    public enum Status {
        CONFIRMED,
        VOIDED
    }

    public Purchase {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(idempotencyKey, "idempotencyKey");
        Objects.requireNonNull(number, "number");
        Objects.requireNonNull(branchId, "branchId");
        Objects.requireNonNull(shiftId, "shiftId");
        Objects.requireNonNull(sellerId, "sellerId");
        Objects.requireNonNull(total, "total");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(createdAt, "createdAt");
        if (lines == null || lines.isEmpty()) {
            throw new BusinessRuleException("La compra necesita al menos una línea");
        }
        lines = List.copyOf(lines);
    }

    public static Purchase create(UUID idempotencyKey, String number, UUID branchId, UUID stationId, UUID shiftId,
                                  UUID sellerId, List<PurchaseLine> lines, Rounding totalRounding, boolean rateExpired,
                                  UUID createdBy, Instant now) {
        if (lines == null || lines.isEmpty()) {
            throw new BusinessRuleException("La compra necesita al menos una línea");
        }
        Money exact = lines.stream().map(PurchaseLine::value).reduce(Money.ZERO, Money::plus);
        return new Purchase(Ids.next(), idempotencyKey, number, branchId, stationId, shiftId, sellerId, lines,
                totalRounding.price(exact), rateExpired, Status.CONFIRMED, createdBy, now, null, null, null);
    }

    /** Amount of cash handed to the seller. */
    public Money paid() {
        return total.rounded();
    }

    /** The same purchase attributed to another seller (when duplicate sellers are merged). */
    public Purchase withSeller(UUID newSellerId) {
        return new Purchase(id, idempotencyKey, number, branchId, stationId, shiftId, newSellerId, lines, total,
                rateExpired, status, createdBy, createdAt, voidReason, voidedBy, voidedAt);
    }

    public Purchase voided(String reason, UUID by, Instant at) {
        if (status == Status.VOIDED) {
            throw new BusinessRuleException("La compra " + number + " ya está anulada");
        }
        if (reason == null || reason.isBlank()) {
            throw new BusinessRuleException("Anular una compra exige un motivo");
        }
        return new Purchase(id, idempotencyKey, number, branchId, stationId, shiftId, sellerId, lines, total,
                rateExpired, Status.VOIDED, createdBy, createdAt, reason.strip(), by, at);
    }
}
