package co.posgomez.persistence.purchase;

import co.posgomez.application.Page;
import co.posgomez.application.purchase.PurchasePorts;
import co.posgomez.domain.cash.CashMovement;
import co.posgomez.domain.cash.Shift;
import co.posgomez.domain.common.Grams;
import co.posgomez.domain.common.Money;
import co.posgomez.domain.common.Purity;
import co.posgomez.domain.gold.WeightEquivalences;
import co.posgomez.domain.common.WeightUnit;
import co.posgomez.domain.gold.Price;
import co.posgomez.domain.ledger.LedgerMovement;
import co.posgomez.domain.purchase.Purchase;
import co.posgomez.domain.purchase.PriceOrigin;
import co.posgomez.domain.purchase.PurchaseLine;
import co.posgomez.domain.purchase.Seller;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static co.posgomez.persistence.Columns.fromHundredths;
import static co.posgomez.persistence.Columns.fromThousandths;
import static co.posgomez.persistence.Columns.hundredths;
import static co.posgomez.persistence.Columns.instant;
import static co.posgomez.persistence.Columns.thousandths;
import static co.posgomez.persistence.Columns.millis;
import static co.posgomez.persistence.Columns.text;
import static co.posgomez.persistence.Columns.uuid;

/** JPA adapters for purchases, shifts, cash and the gold ledger (cloud and station). */
@Configuration
public class PurchaseRepositories {

    @Bean
    PurchasePorts.SellerRepository sellerRepository(SellerJpa jpa) {
        return new PurchasePorts.SellerRepository() {
            public void save(Seller s) {
                SellerEntity e = jpa.findById(s.id().toString()).orElseGet(SellerEntity::new);
                e.id = s.id().toString();
                e.documentType = s.documentType().name();
                e.documentNumber = s.documentNumber();
                e.name = s.name();
                e.phone = s.phone();
                e.dataConsent = s.dataConsent();
                e.createdAtMs = s.createdAt().toEpochMilli();
                e.mergedInto = s.mergedInto() == null ? null : s.mergedInto().toString();
                jpa.save(e);
            }

            public Optional<Seller> byId(UUID id) {
                return jpa.findById(id.toString()).map(PurchaseRepositories::seller);
            }

            public List<Seller> search(String text, Page page) {
                return jpa.search(text.toLowerCase(java.util.Locale.ROOT), PageRequest.of(page.number(), page.size())).stream()
                        .map(PurchaseRepositories::seller).toList();
            }

            public Optional<Seller> byDocument(Seller.DocumentType type, String number) {
                return jpa.findFirstByDocumentTypeAndDocumentNumberOrderByCreatedAtMsAsc(type.name(), number)
                        .map(PurchaseRepositories::seller);
            }
        };
    }

    @Bean
    PurchasePorts.PurchaseRepository purchaseRepository(PurchaseJpa jpa, PurchaseLineJpa lines) {
        return new PurchasePorts.PurchaseRepository() {
            public void save(Purchase p) {
                PurchaseEntity e = jpa.findById(p.id().toString()).orElseGet(PurchaseEntity::new);
                boolean isNew = e.id == null;
                e.id = p.id().toString();
                e.idempotencyKey = p.idempotencyKey().toString();
                e.number = p.number();
                e.branchId = p.branchId().toString();
                e.stationId = text(p.stationId());
                e.shiftId = p.shiftId().toString();
                e.sellerId = p.sellerId().toString();
                e.exactCents = p.total().exact().cents();
                e.paidCents = p.total().rounded().cents();
                e.rateExpired = p.rateExpired();
                e.status = p.status().name();
                e.createdBy = text(p.createdBy());
                e.createdAtMs = p.createdAt().toEpochMilli();
                e.voidReason = p.voidReason();
                e.voidedBy = text(p.voidedBy());
                e.voidedAtMs = millis(p.voidedAt());
                jpa.save(e);
                if (isNew) {
                    int position = 0;
                    for (PurchaseLine l : p.lines()) {
                        lines.save(lineEntity(p.id(), position++, l));
                    }
                }
            }

            public Optional<Purchase> byId(UUID id) {
                return jpa.findById(id.toString()).map(e -> purchase(e, lines));
            }

            public Optional<Purchase> byIdempotencyKey(UUID key) {
                return jpa.findByIdempotencyKey(key.toString()).map(e -> purchase(e, lines));
            }

            public List<Purchase> bySeller(UUID sellerId) {
                return jpa.findBySellerId(sellerId.toString()).stream().map(e -> purchase(e, lines)).toList();
            }

            public List<Purchase> latest(UUID branchId, Page p) {
                PageRequest page = PageRequest.of(p.number(), p.size());
                List<PurchaseEntity> found = branchId == null ? jpa.findAllByOrderByCreatedAtMsDesc(page)
                        : jpa.findByBranchIdOrderByCreatedAtMsDesc(branchId.toString(), page);
                return found.stream().map(e -> purchase(e, lines)).toList();
            }

            public List<Purchase> between(UUID branchId, java.time.Instant from, java.time.Instant to) {
                long f = from.toEpochMilli();
                long t = to.toEpochMilli();
                return (branchId == null ? jpa.findByCreatedAtMsGreaterThanEqualAndCreatedAtMsLessThan(f, t)
                        : jpa.findByBranchIdAndCreatedAtMsGreaterThanEqualAndCreatedAtMsLessThan(branchId.toString(), f, t))
                        .stream().map(e -> purchase(e, lines)).toList();
            }

            public List<PurchasePorts.VaultItem> inVault(UUID branchId) {
                return lines.inVault(branchId.toString()).stream().map(row -> {
                    PurchaseLineEntity l = (PurchaseLineEntity) row[0];
                    PurchaseEntity p = (PurchaseEntity) row[1];
                    return new PurchasePorts.VaultItem(uuid(p.id), p.number, uuid(p.branchId), line(l));
                }).toList();
            }

            public void assignToLot(java.util.Collection<UUID> lineIds, UUID lotId) {
                lines.flush();
                lines.assignToLot(lineIds.stream().map(UUID::toString).toList(), lotId.toString());
            }

            public void releaseFromLot(java.util.Collection<UUID> lineIds, UUID lotId) {
                lines.flush();
                lines.releaseFromLot(lineIds.stream().map(UUID::toString).toList(), lotId.toString());
            }

            public long highestNumber(String prefix) {
                String max = jpa.highestNumber(prefix, prefix.length() + 7);
                return max == null ? 0 : Long.parseLong(max.substring(prefix.length() + 1));
            }

            public Optional<UUID> lotOfLine(UUID lineId) {
                return lines.findById(lineId.toString()).map(l -> l.lotId).map(UUID::fromString);
            }

            public boolean anyLineInLot(UUID purchaseId) {
                return lines.existsByPurchaseIdAndLotIdIsNotNull(purchaseId.toString());
            }
        };
    }

    @Bean
    PurchasePorts.ShiftRepository shiftRepository(ShiftJpa jpa) {
        return new PurchasePorts.ShiftRepository() {
            public void save(Shift s) {
                ShiftEntity e = jpa.findById(s.id().toString()).orElseGet(ShiftEntity::new);
                e.id = s.id().toString();
                e.branchId = s.branchId().toString();
                e.stationId = text(s.stationId());
                e.openingCents = s.openingCash().cents();
                e.openedBy = text(s.openedBy());
                e.openedAtMs = s.openedAt().toEpochMilli();
                e.status = s.status().name();
                e.expectedCents = s.expectedCash() == null ? null : s.expectedCash().cents();
                e.countedCents = s.countedCash() == null ? null : s.countedCash().cents();
                e.differenceCents = s.difference() == null ? null : s.difference().movePointRight(2).longValueExact();
                e.closedBy = text(s.closedBy());
                e.closedAtMs = millis(s.closedAt());
                jpa.save(e);
            }

            public Optional<Shift> byId(UUID id) {
                return jpa.findById(id.toString()).map(PurchaseRepositories::shift);
            }

            public List<Shift> latest(UUID branchId, Page p) {
                PageRequest page = PageRequest.of(p.number(), p.size());
                return (branchId == null ? jpa.findAllByOrderByOpenedAtMsDesc(page)
                        : jpa.findByBranchIdOrderByOpenedAtMsDesc(branchId.toString(), page))
                        .stream().map(PurchaseRepositories::shift).toList();
            }

            public List<Shift> between(UUID branchId, java.time.Instant from, java.time.Instant to) {
                long f = from.toEpochMilli();
                long t = to.toEpochMilli();
                return (branchId == null ? jpa.findByOpenedAtMsGreaterThanEqualAndOpenedAtMsLessThan(f, t)
                        : jpa.findByBranchIdAndOpenedAtMsGreaterThanEqualAndOpenedAtMsLessThan(branchId.toString(), f, t))
                        .stream().map(PurchaseRepositories::shift).toList();
            }

            public List<Shift> allOpen(UUID branchId) {
                String open = Shift.Status.OPEN.name();
                return (branchId == null ? jpa.findByStatus(open) : jpa.findByBranchIdAndStatus(branchId.toString(), open))
                        .stream().map(PurchaseRepositories::shift).toList();
            }

            public Optional<Shift> openFor(UUID branchId, UUID stationId) {
                String open = Shift.Status.OPEN.name();
                return (stationId == null
                        ? jpa.findFirstByBranchIdAndStationIdIsNullAndStatus(branchId.toString(), open)
                        : jpa.findFirstByBranchIdAndStationIdAndStatus(branchId.toString(), stationId.toString(), open))
                        .map(PurchaseRepositories::shift);
            }
        };
    }

    @Bean
    PurchasePorts.CashMovementRepository cashMovementRepository(CashMovementJpa jpa) {
        return new PurchasePorts.CashMovementRepository() {
            public void save(CashMovement m) {
                CashMovementEntity e = new CashMovementEntity();
                e.id = m.id().toString();
                e.shiftId = m.shiftId().toString();
                e.branchId = m.branchId().toString();
                e.type = m.type().name();
                e.amountCents = m.amount().cents();
                e.reference = text(m.reference());
                e.note = m.note();
                e.createdBy = text(m.createdBy());
                e.createdAtMs = m.createdAt().toEpochMilli();
                jpa.save(e);
            }

            public Optional<CashMovement> byId(UUID id) {
                return jpa.findById(id.toString()).map(PurchaseRepositories::cashMovement);
            }

            public List<CashMovement> byShift(UUID shiftId) {
                return jpa.findByShiftIdOrderByCreatedAtMsAsc(shiftId.toString()).stream()
                        .map(PurchaseRepositories::cashMovement).toList();
            }
        };
    }

    @Bean
    PurchasePorts.LedgerRepository ledgerRepository(LedgerMovementJpa jpa) {
        return new PurchasePorts.LedgerRepository() {
            public void save(LedgerMovement m) {
                LedgerMovementEntity e = new LedgerMovementEntity();
                e.id = m.id().toString();
                e.branchId = m.branchId().toString();
                e.karatId = m.karatId().toString();
                e.purityThousandths = m.purity().thousandths();
                e.grossMg = m.grossGrams().milligrams();
                e.fineMg = m.fineGrams().milligrams();
                e.direction = m.direction().name();
                e.type = m.type().name();
                e.documentId = m.documentId().toString();
                e.occurredAtMs = m.occurredAt().toEpochMilli();
                jpa.save(e);
            }

            public Optional<LedgerMovement> byId(UUID id) {
                return jpa.findById(id.toString()).map(e -> new LedgerMovement(uuid(e.id), uuid(e.branchId),
                        uuid(e.karatId), new Purity(e.purityThousandths), Grams.fromMilligrams(e.grossMg),
                        Grams.fromMilligrams(e.fineMg), LedgerMovement.Direction.valueOf(e.direction),
                        LedgerMovement.Type.valueOf(e.type), uuid(e.documentId), instant(e.occurredAtMs)));
            }

            public List<PurchasePorts.Balance> balances(UUID branchId) {
                List<PurchasePorts.Balance> result = new ArrayList<>();
                for (Object[] row : jpa.balances(text(branchId))) {
                    result.add(new PurchasePorts.Balance(uuid((String) row[0]), uuid((String) row[1]),
                            BigDecimal.valueOf(((Number) row[2]).longValue(), 3),
                            BigDecimal.valueOf(((Number) row[3]).longValue(), 3)));
                }
                return result;
            }
        };
    }

    @Bean
    PurchasePorts.ReceiptNumbers receiptNumbers(ReceiptSequenceJpa jpa) {
        return new PurchasePorts.ReceiptNumbers() {
            public long next(String prefix) {
                ReceiptSequenceEntity e = locked(prefix);
                e.lastValue++;
                jpa.save(e);
                return e.lastValue;
            }

            public long last(String prefix) {
                return jpa.findById(prefix).map(e -> e.lastValue).orElse(0L);
            }

            public void setLast(String prefix, long last) {
                ReceiptSequenceEntity e = locked(prefix);
                e.lastValue = last;
                jpa.save(e);
            }

            private ReceiptSequenceEntity locked(String prefix) {
                return jpa.lockByPrefix(prefix).orElseGet(() -> {
                    ReceiptSequenceEntity created = new ReceiptSequenceEntity();
                    created.prefix = prefix;
                    created.lastValue = 0;
                    return created;
                });
            }
        };
    }

    // ---------- Conversion ----------

    static Seller seller(SellerEntity e) {
        return new Seller(uuid(e.id), Seller.DocumentType.valueOf(e.documentType), e.documentNumber, e.name, e.phone,
                e.dataConsent, instant(e.createdAtMs), uuid(e.mergedInto));
    }

    static PurchaseLineEntity lineEntity(UUID purchaseId, int position, PurchaseLine l) {
        PurchaseLineEntity e = new PurchaseLineEntity();
        e.id = l.id().toString();
        e.purchaseId = purchaseId.toString();
        e.position = position;
        e.description = l.description();
        e.goldType = l.goldType().name();
        e.pieces = l.pieces();
        e.weightUnit = l.weightUnit().name();
        e.unitMg = l.weightUnit() == WeightUnit.TROY_OUNCE ? 0 : Math.toIntExact(new Grams(l.unitGrams()).milligrams());
        e.karatId = l.karatId().toString();
        e.karatCode = l.karatCode();
        e.purityThousandths = l.purity().thousandths();
        e.grossMg = l.grossGrams().milligrams();
        e.deductionMg = l.deductionGrams().movePointRight(3).longValueExact();
        e.ratePriceCents = l.ratePricePerGram().cents();
        e.priceCents = l.pricePerGram().cents();
        PriceOrigin o = l.origin();
        if (o != null) {
            e.rateId = text(o.rateId());
            e.rateSource = o.rateSource();
            e.quoteId = text(o.quoteId());
            e.quoteFineCents = o.quoteFineGramPrice() == null ? null : o.quoteFineGramPrice().cents();
            e.quoteTrmMilli = o.quoteTrm() == null ? null : thousandths(o.quoteTrm());
            e.rateMarginHundredths = o.margin() == null ? null : hundredths(o.margin());
            e.priceReason = o.adjustmentReason();
            e.priceAdjustedBy = text(o.adjustedBy());
        }
        return e;
    }

    static Purchase purchase(PurchaseEntity e, PurchaseLineJpa linesJpa) {
        List<PurchaseLine> lines = linesJpa.findByPurchaseIdOrderByPositionAsc(e.id).stream()
                .map(PurchaseRepositories::line).toList();
        return new Purchase(uuid(e.id), uuid(e.idempotencyKey), e.number, uuid(e.branchId), uuid(e.stationId),
                uuid(e.shiftId), uuid(e.sellerId), lines,
                new Price(Money.fromCents(e.exactCents), Money.fromCents(e.paidCents)), e.rateExpired,
                Purchase.Status.valueOf(e.status), uuid(e.createdBy), instant(e.createdAtMs), e.voidReason,
                uuid(e.voidedBy), instant(e.voidedAtMs));
    }

    static PurchaseLine line(PurchaseLineEntity l) {
        return new PurchaseLine(uuid(l.id), l.description, PurchaseLine.GoldType.valueOf(l.goldType), l.pieces,
                uuid(l.karatId), l.karatCode, new Purity(l.purityThousandths),
                Grams.fromMilligrams(l.grossMg), BigDecimal.valueOf(l.deductionMg, 3).setScale(3, RoundingMode.UNNECESSARY),
                Money.fromCents(l.ratePriceCents), Money.fromCents(l.priceCents), WeightUnit.valueOf(l.weightUnit),
                WeightUnit.valueOf(l.weightUnit) == WeightUnit.TROY_OUNCE ? WeightEquivalences.TROY_OUNCE_GRAMS
                        : Grams.fromMilligrams(l.unitMg).value(),
                l.rateId == null ? null : new PriceOrigin(uuid(l.rateId), l.rateSource, uuid(l.quoteId),
                        l.quoteFineCents == null ? null : Money.fromCents(l.quoteFineCents),
                        l.quoteTrmMilli == null ? null : fromThousandths(l.quoteTrmMilli),
                        l.rateMarginHundredths == null ? null : fromHundredths(l.rateMarginHundredths),
                        l.priceReason, uuid(l.priceAdjustedBy)));
    }

    static Shift shift(ShiftEntity e) {
        return new Shift(uuid(e.id), uuid(e.branchId), uuid(e.stationId), Money.fromCents(e.openingCents),
                uuid(e.openedBy), instant(e.openedAtMs), Shift.Status.valueOf(e.status),
                e.expectedCents == null ? null : Money.fromCents(e.expectedCents),
                e.countedCents == null ? null : Money.fromCents(e.countedCents),
                e.differenceCents == null ? null : BigDecimal.valueOf(e.differenceCents, 2), uuid(e.closedBy),
                instant(e.closedAtMs));
    }

    static CashMovement cashMovement(CashMovementEntity e) {
        return new CashMovement(uuid(e.id), uuid(e.shiftId), uuid(e.branchId), CashMovement.Type.valueOf(e.type),
                Money.fromCents(e.amountCents), uuid(e.reference), e.note, uuid(e.createdBy), instant(e.createdAtMs));
    }
}
