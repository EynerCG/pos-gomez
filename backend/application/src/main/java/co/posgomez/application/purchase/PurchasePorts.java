package co.posgomez.application.purchase;

import co.posgomez.application.Page;
import co.posgomez.domain.cash.CashMovement;
import co.posgomez.domain.cash.Shift;
import co.posgomez.domain.ledger.LedgerMovement;
import co.posgomez.domain.purchase.Purchase;
import co.posgomez.domain.purchase.PurchaseLine;
import co.posgomez.domain.purchase.Seller;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Output ports for purchases, cash shifts and the gold ledger. */
public final class PurchasePorts {

    private PurchasePorts() {
    }

    public interface SellerRepository {
        void save(Seller seller);

        Optional<Seller> byId(UUID id);

        Optional<Seller> byDocument(Seller.DocumentType type, String number);

        /** Active sellers (not merged) whose name or document contains the text (case ignored), by name. */
        List<Seller> search(String text, Page page);
    }

    public interface PurchaseRepository {
        /** Inserts or updates the purchase and its lines. */
        void save(Purchase purchase);

        Optional<Purchase> byId(UUID id);

        Optional<Purchase> byIdempotencyKey(UUID key);

        /** Every purchase of a seller, any branch. */
        List<Purchase> bySeller(UUID sellerId);

        /**
         * Most recent first.
         *
         * @param branchId null for every branch
         */
        List<Purchase> latest(UUID branchId, Page page);

        /**
         * Purchases created in [from, to).
         *
         * @param branchId null for every branch
         */
        List<Purchase> between(UUID branchId, Instant from, Instant to);

        /** Lines of confirmed purchases of a branch that are still in the vault (not in a crucible lot). */
        List<VaultItem> inVault(UUID branchId);

        /** Marks the lines as part of a crucible lot: they leave the vault. */
        void assignToLot(Collection<UUID> lineIds, UUID lotId);

        /** The lines of a cancelled lot go back to the vault (only those still in that lot). */
        void releaseFromLot(Collection<UUID> lineIds, UUID lotId);

        /** Highest sequence used in the purchase numbers of a prefix (PREFIX-000123 → 123); 0 if none. */
        long highestNumber(String prefix);

        boolean anyLineInLot(UUID purchaseId);

        /** Lot a purchased item is in; empty while it is in the vault. */
        Optional<UUID> lotOfLine(UUID lineId);
    }

    /** A purchased item still in the vault. */
    public record VaultItem(UUID purchaseId, String purchaseNumber, UUID branchId, PurchaseLine line) {
    }

    public interface ShiftRepository {
        void save(Shift shift);

        Optional<Shift> byId(UUID id);

        /** @param stationId null for the web shift of the branch */
        Optional<Shift> openFor(UUID branchId, UUID stationId);

        /** @param branchId null for every branch */
        List<Shift> allOpen(UUID branchId);

        /** Open and closed shifts, most recent first. @param branchId null for every branch */
        List<Shift> latest(UUID branchId, Page page);

        /** Shifts opened in [from, to). @param branchId null for every branch */
        List<Shift> between(UUID branchId, Instant from, Instant to);
    }

    public interface CashMovementRepository {
        void save(CashMovement movement);

        Optional<CashMovement> byId(UUID id);

        List<CashMovement> byShift(UUID shiftId);
    }

    public interface LedgerRepository {
        void save(LedgerMovement movement);

        Optional<LedgerMovement> byId(UUID id);

        /**
         * Balance per branch and karat (inflows minus outflows).
         *
         * @param branchId null for every branch
         */
        List<Balance> balances(UUID branchId);
    }

    public record Balance(UUID branchId, UUID karatId, BigDecimal grams, BigDecimal fineGrams) {
    }

    /** Receipt numbering: returns the next number for a prefix, never repeated. */
    public interface ReceiptNumbers {
        long next(String prefix);

        /** Last number given for a prefix; 0 if none. */
        long last(String prefix);

        void setLast(String prefix, long last);
    }
}
