package co.posgomez.persistence.smelting;

import co.posgomez.application.Page;
import co.posgomez.application.smelting.SmeltingService;
import co.posgomez.domain.common.Grams;
import co.posgomez.domain.common.Money;
import co.posgomez.domain.common.Purity;
import co.posgomez.domain.smelting.SmeltingLot;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.PageRequest;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static co.posgomez.persistence.Columns.instant;
import static co.posgomez.persistence.Columns.millis;
import static co.posgomez.persistence.Columns.text;
import static co.posgomez.persistence.Columns.uuid;

/** JPA adapter for crucible lots (cloud and station). Inputs are written once, when the lot is created. */
@Configuration
public class SmeltingRepositories {

    @Bean
    SmeltingService.SmeltingRepository smeltingRepository(SmeltingLotJpa jpa, SmeltingInputJpa inputs) {
        return new SmeltingService.SmeltingRepository() {
            public void save(SmeltingLot lot) {
                SmeltingLotEntity e = jpa.findById(lot.id().toString()).orElseGet(SmeltingLotEntity::new);
                boolean isNew = e.id == null;
                e.id = lot.id().toString();
                e.number = lot.number();
                e.branchId = lot.branchId().toString();
                e.stationId = text(lot.stationId());
                e.status = lot.status().name();
                e.createdBy = text(lot.createdBy());
                e.createdAtMs = lot.createdAt().toEpochMilli();
                e.grainMg = lot.grainGrams() == null ? null : lot.grainGrams().milligrams();
                e.smeltedAtMs = millis(lot.smeltedAt());
                e.assayedThousandths = lot.assayedPurity() == null ? null : lot.assayedPurity().thousandths();
                e.assaySource = lot.assaySource();
                SmeltingLot.Sale s = lot.sale();
                e.buyer = s == null ? null : s.buyer();
                e.buyerTaxId = s == null ? null : s.buyerTaxId();
                e.fineSettledMg = s == null ? null : s.fineGramsSettled().milligrams();
                e.pricePerFineCents = s == null ? null : s.pricePerFineGram().cents();
                e.deductionsCents = s == null ? null : s.deductions().cents();
                e.receivedCents = s == null ? null : s.amountReceived().cents();
                e.soldAtMs = s == null ? null : millis(s.soldAt());
                e.soldBy = s == null ? null : text(s.soldBy());
                e.notes = lot.notes();
                SmeltingLot.Cancellation c = lot.cancellation();
                e.cancelReason = c == null ? null : c.reason();
                e.cancelledAtMs = c == null ? null : millis(c.at());
                e.cancelledBy = c == null ? null : text(c.by());
                jpa.save(e);
                if (isNew) {
                    for (SmeltingLot.Input i : lot.inputs()) {
                        SmeltingInputEntity in = new SmeltingInputEntity();
                        in.purchaseLineId = i.purchaseLineId().toString();
                        in.lotId = e.id;
                        in.purchaseId = i.purchaseId().toString();
                        in.karatId = i.karatId().toString();
                        in.purityThousandths = i.purity().thousandths();
                        in.netMg = i.netGrams().milligrams();
                        in.fineMg = i.fineGrams().milligrams();
                        in.costCents = i.cost().cents();
                        inputs.save(in);
                    }
                }
            }

            public Optional<SmeltingLot> byId(UUID id) {
                return jpa.findById(id.toString()).map(e -> lot(e, inputs));
            }

            public List<SmeltingLot> latest(UUID branchId, Page p) {
                PageRequest page = PageRequest.of(p.number(), p.size());
                return (branchId == null ? jpa.findAllByOrderByCreatedAtMsDesc(page)
                        : jpa.findByBranchIdOrderByCreatedAtMsDesc(branchId.toString(), page))
                        .stream().map(e -> lot(e, inputs)).toList();
            }

            public List<SmeltingLot> between(UUID branchId, java.time.Instant from, java.time.Instant to) {
                long f = from.toEpochMilli();
                long t = to.toEpochMilli();
                return (branchId == null ? jpa.findByCreatedAtMsGreaterThanEqualAndCreatedAtMsLessThan(f, t)
                        : jpa.findByBranchIdAndCreatedAtMsGreaterThanEqualAndCreatedAtMsLessThan(branchId.toString(), f, t))
                        .stream().map(e -> lot(e, inputs)).toList();
            }

            public List<SmeltingLot> unsold(UUID branchId) {
                List<String> open = List.of(SmeltingLot.Status.IN_CRUCIBLE.name(), SmeltingLot.Status.SMELTED.name(),
                        SmeltingLot.Status.ASSAYED.name());
                return (branchId == null ? jpa.findByStatusIn(open)
                        : jpa.findByBranchIdAndStatusIn(branchId.toString(), open))
                        .stream().map(e -> lot(e, inputs)).toList();
            }

            public long highestNumber(String series) {
                String max = jpa.highestNumber(series);
                return max == null ? 0 : Long.parseLong(max.substring(series.length()));
            }
        };
    }

    static SmeltingLot lot(SmeltingLotEntity e, SmeltingInputJpa inputsJpa) {
        List<SmeltingLot.Input> inputs = inputsJpa.findByLotId(e.id).stream()
                .map(i -> new SmeltingLot.Input(uuid(i.purchaseLineId), uuid(i.purchaseId), uuid(i.karatId),
                        new Purity(i.purityThousandths), Grams.fromMilligrams(i.netMg), Grams.fromMilligrams(i.fineMg),
                        Money.fromCents(i.costCents)))
                .toList();
        SmeltingLot.Sale sale = e.buyer == null ? null : new SmeltingLot.Sale(e.buyer, e.buyerTaxId,
                Grams.fromMilligrams(e.fineSettledMg), Money.fromCents(e.pricePerFineCents),
                Money.fromCents(e.deductionsCents), Money.fromCents(e.receivedCents), instant(e.soldAtMs), uuid(e.soldBy));
        return new SmeltingLot(uuid(e.id), e.number, uuid(e.branchId), uuid(e.stationId), inputs,
                SmeltingLot.Status.valueOf(e.status), uuid(e.createdBy), instant(e.createdAtMs),
                e.grainMg == null ? null : Grams.fromMilligrams(e.grainMg), instant(e.smeltedAtMs),
                e.assayedThousandths == null ? null : new Purity(e.assayedThousandths), e.assaySource, sale, e.notes,
                e.cancelReason == null ? null
                        : new SmeltingLot.Cancellation(e.cancelReason, instant(e.cancelledAtMs), uuid(e.cancelledBy)));
    }
}
