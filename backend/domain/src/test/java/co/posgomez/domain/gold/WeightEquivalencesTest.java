package co.posgomez.domain.gold;

import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.common.Grams;
import co.posgomez.domain.common.Money;
import co.posgomez.domain.common.WeightUnit;
import co.posgomez.domain.purchase.PurchaseLine;
import co.posgomez.domain.common.Purity;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WeightEquivalencesTest {

    final WeightEquivalences banRep = WeightEquivalences.BANCO_DE_LA_REPUBLICA;

    @Test
    void convertsTraditionalUnitsToGrams() {
        assertThat(banRep.toGrams(new BigDecimal("1"), WeightUnit.CASTELLANO).value()).isEqualByComparingTo("4.600");
        assertThat(banRep.toGrams(new BigDecimal("3"), WeightUnit.TOMIN).value()).isEqualByComparingTo("1.725");
        assertThat(banRep.toGrams(new BigDecimal("2"), WeightUnit.REAL).value()).isEqualByComparingTo("0.574");
        assertThat(banRep.toGrams(new BigDecimal("2.5"), null).value()).isEqualByComparingTo("2.500");
        // 1 troy ounce = 31.1034768 g, rounded to the milligram.
        assertThat(banRep.toGrams(BigDecimal.ONE, WeightUnit.TROY_OUNCE).value()).isEqualByComparingTo("31.103");
        assertThat(banRep.fromGrams(new BigDecimal("9.2"), WeightUnit.CASTELLANO)).isEqualByComparingTo("2.000");
        assertThatThrownBy(() -> banRep.toGrams(null, WeightUnit.GRAM)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void pricePerUnitAndBreakdown() {
        assertThat(banRep.pricePer(Money.cop("263700"), WeightUnit.CASTELLANO)).isEqualTo(Money.cop("1213020"));
        assertThat(banRep.pricePer(Money.cop("263700"), WeightUnit.TOMIN)).isEqualTo(Money.cop("151627.50"));

        assertThat(banRep.breakdown(Grams.of("6.325")).text()).isEqualTo("1 castellano 3 tomines");
        assertThat(banRep.breakdown(Grams.of("9.5")).text()).isEqualTo("2 castellanos + 0,300 g");
        assertThat(banRep.breakdown(Grams.of("0.6")).text()).isEqualTo("1 tomín + 0,025 g");
        assertThat(banRep.breakdown(Grams.of("0.3")).text()).isEqualTo("0,300 g");
        assertThat(banRep.breakdown(Grams.of("10.35")))
                .isEqualTo(new WeightEquivalences.Breakdown(2, 2, new BigDecimal("0.000")));
    }

    @Test
    void validatesTheEquivalences() {
        assertThatThrownBy(() -> new WeightEquivalences(new BigDecimal("4.6"), new BigDecimal("0.575"), BigDecimal.ZERO))
                .isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> new WeightEquivalences(new BigDecimal("11"), new BigDecimal("0.575"), new BigDecimal("0.287")))
                .isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> new WeightEquivalences(new BigDecimal("4.6"), new BigDecimal("0.2"), new BigDecimal("0.287")))
                .isInstanceOf(BusinessRuleException.class);
        WeightEquivalences local = new WeightEquivalences(new BigDecimal("4.55"), new BigDecimal("0.56875"), new BigDecimal("0.284"));
        assertThat(local.gramsPer(WeightUnit.TOMIN)).isEqualByComparingTo("0.569");
        assertThat(local.gramsPer(WeightUnit.GRAM)).isEqualByComparingTo("1");
    }

    @Test
    void theLineRemembersTheUnitItWasWeighedIn() {
        PurchaseLine line = PurchaseLine.create("Oro de mina", PurchaseLine.GoldType.SMELTED, null, UUID.randomUUID(), "MINA",
                new Purity(900), banRep.toGrams(new BigDecimal("2.5"), WeightUnit.CASTELLANO), null, Money.cop("300000"),
                null, WeightUnit.CASTELLANO, banRep.gramsPer(WeightUnit.CASTELLANO));
        assertThat(line.grossGrams().value()).isEqualByComparingTo("11.500");
        assertThat(line.grossInUnit()).isEqualByComparingTo("2.500");
        assertThat(line.value()).isEqualTo(Money.cop("3450000"));

        PurchaseLine grams = PurchaseLine.create("Oro", UUID.randomUUID(), "18K", new Purity(750), Grams.of("5"), null,
                Money.cop("263700"), null);
        assertThat(grams.weightUnit()).isEqualTo(WeightUnit.GRAM);
        assertThat(grams.unitGrams()).isEqualByComparingTo("1");
        assertThatThrownBy(() -> PurchaseLine.create("X", PurchaseLine.GoldType.LOOSE, null, UUID.randomUUID(), "18K",
                new Purity(750), Grams.of("5"), null, Money.cop("1"), null, WeightUnit.TOMIN, BigDecimal.ZERO))
                .isInstanceOf(BusinessRuleException.class);
    }
}
