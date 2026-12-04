package co.posgomez.domain.smelting;

import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.common.Grams;
import co.posgomez.domain.common.Ids;
import co.posgomez.domain.common.Money;
import co.posgomez.domain.common.Purity;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SmeltingLotTest {

    private static final Instant NOW = Instant.parse("2026-12-02T15:00:00Z");

    private SmeltingLot.Input input(String net, String fine, String cost) {
        return new SmeltingLot.Input(Ids.next(), Ids.next(), Ids.next(), new Purity(750), Grams.of(net), Grams.of(fine),
                Money.cop(cost));
    }

    @Test
    void fullFlowWithLossAssayAndProfit() {
        SmeltingLot lot = SmeltingLot.create("C1-L000001", Ids.next(), null,
                List.of(input("4.900", "3.675", "1292130"), input("10.000", "7.500", "2637000")), "Primer lote", null, NOW);
        assertThat(lot.inputNetGrams()).isEqualTo(Grams.of("14.900"));
        assertThat(lot.cost()).isEqualTo(Money.cop("3929130"));
        assertThat(lot.lossPercent()).isNull();

        SmeltingLot smelted = lot.smelted(Grams.of("14.700"), NOW);
        assertThat(smelted.lossGrams()).isEqualByComparingTo("0.200");
        assertThat(smelted.lossPercent()).isEqualByComparingTo("1.34");
        assertThat(smelted.lossAboveTolerance(new BigDecimal("1.5"))).isFalse();
        assertThat(smelted.lossAboveTolerance(new BigDecimal("1"))).isTrue();
        assertThat(smelted.fineGrams()).isEqualTo(Grams.of("11.175"));

        SmeltingLot assayed = smelted.assayed(new Purity(745), "Laboratorio");
        // 14.700 × 0.745 = 10.9515 → 10.952 g fine.
        assertThat(assayed.fineGrams()).isEqualTo(Grams.of("10.952"));

        SmeltingLot.Sale sale = SmeltingLot.Sale.settle("Fundidora del Valle", "900111222", assayed.fineGrams(),
                Money.cop("395000"), Money.cop("80000"), NOW, null);
        // 10.952 × 395,000 = 4,326,040 − 80,000 = 4,246,040.
        assertThat(sale.amountReceived()).isEqualTo(Money.cop("4246040"));
        SmeltingLot sold = assayed.sold(sale);
        assertThat(sold.profit()).isEqualByComparingTo("316910");
        assertThat(sold.status()).isEqualTo(SmeltingLot.Status.SOLD);
        assertThatThrownBy(() -> sold.sold(sale)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void aVeryHighLossMustBeConfirmedAndTheGrainCanBeCorrected() {
        SmeltingLot lot = SmeltingLot.create("L1", Ids.next(), null, List.of(input("89", "86.330", "27723500")), null,
                null, NOW);
        // 2.670 g out of 89 g is a 97 % loss: almost surely a typing mistake.
        assertThatThrownBy(() -> lot.smelted(Grams.of("2.670"), NOW))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("97 %");
        SmeltingLot smelted = lot.smelted(Grams.of("2.670"), NOW, true);
        // The fine gold can never be more than the grain that came out.
        assertThat(smelted.fineGrams()).isEqualTo(Grams.of("2.670"));

        SmeltingLot corrected = smelted.grainCorrected(Grams.of("86.700"), false);
        assertThat(corrected.lossPercent()).isEqualByComparingTo("2.58");
        assertThat(corrected.fineGrams()).isEqualTo(Grams.of("86.330"));
        assertThat(corrected.smeltedAt()).isEqualTo(smelted.smeltedAt());
        assertThatThrownBy(() -> lot.grainCorrected(Grams.of("80"), false)).isInstanceOf(BusinessRuleException.class);
        SmeltingLot assayed = corrected.assayed(new Purity(970), null);
        assertThatThrownBy(() -> assayed.grainCorrected(Grams.of("80"), false)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void aLotCanBeCancelledOnlyBeforeSmelting() {
        SmeltingLot lot = SmeltingLot.create("L1", Ids.next(), null, List.of(input("5", "3.75", "1000")), null, null, NOW);
        assertThatThrownBy(() -> lot.cancelled(" ", null, NOW)).isInstanceOf(BusinessRuleException.class);
        SmeltingLot cancelled = lot.cancelled("Se armó con piezas equivocadas", null, NOW);
        assertThat(cancelled.status()).isEqualTo(SmeltingLot.Status.CANCELLED);
        assertThat(cancelled.cancellation().reason()).isEqualTo("Se armó con piezas equivocadas");
        assertThatThrownBy(() -> cancelled.smelted(Grams.of("4"), NOW)).isInstanceOf(BusinessRuleException.class);
        SmeltingLot smelted = lot.smelted(Grams.of("4.9"), NOW);
        assertThatThrownBy(() -> smelted.cancelled("Tarde", null, NOW)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void invalidSteps() {
        SmeltingLot lot = SmeltingLot.create("L1", Ids.next(), null, List.of(input("5", "3.75", "1000")), null, null, NOW);
        assertThatThrownBy(() -> lot.smelted(Grams.of("6"), NOW)).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> lot.assayed(new Purity(700), null)).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> lot.sold(null)).isInstanceOf(BusinessRuleException.class);
        SmeltingLot smelted = lot.smelted(Grams.of("4.9"), NOW);
        assertThatThrownBy(() -> smelted.smelted(Grams.of("4"), NOW)).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> SmeltingLot.Sale.settle("X", null, Grams.of("1"), Money.cop("100"), Money.cop("101"), NOW, null))
                .isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> SmeltingLot.Sale.settle(" ", null, Grams.of("1"), Money.cop("100"), Money.ZERO, NOW, null))
                .isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> SmeltingLot.create("L2", Ids.next(), null, List.of(), null, null, NOW))
                .isInstanceOf(BusinessRuleException.class);
    }
}
