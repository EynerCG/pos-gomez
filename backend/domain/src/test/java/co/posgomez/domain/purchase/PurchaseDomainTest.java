package co.posgomez.domain.purchase;

import co.posgomez.domain.cash.CashMovement;
import co.posgomez.domain.cash.Shift;
import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.common.Grams;
import co.posgomez.domain.common.Ids;
import co.posgomez.domain.common.Money;
import co.posgomez.domain.common.Purity;
import co.posgomez.domain.gold.Rounding;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PurchaseDomainTest {

    private static final Instant NOW = Instant.parse("2026-12-02T15:00:00Z");
    private final UUID karat = Ids.next();
    private final UUID branch = Ids.next();

    private PurchaseLine ring() {
        // 5.20 g on the scale, 0.30 g of stones: 4.90 g net of 18K at $263,700.
        return PurchaseLine.create("Anillo", karat, "18K", new Purity(750), Grams.of("5.20"), new BigDecimal("0.30"),
                Money.cop("263700"), null);
    }

    @Test
    void lineWeightsAndValue() {
        PurchaseLine line = ring();
        assertThat(line.netGrams()).isEqualTo(Grams.of("4.900"));
        assertThat(line.fineGrams()).isEqualTo(Grams.of("3.675"));
        assertThat(line.value()).isEqualTo(Money.cop("1292130"));
        assertThat(line.adjustmentPercent()).isEqualByComparingTo("0");
        PurchaseLine adjusted = PurchaseLine.create("Cadena", karat, "18K", new Purity(750), Grams.of("10"), null,
                Money.cop("263700"), Money.cop("271611"));
        assertThat(adjusted.adjustmentPercent()).isEqualByComparingTo("3");
    }

    @Test
    void totalIsTheSumOfLinesWithTheTotalRounding() {
        PurchaseLine chain = PurchaseLine.create("Cadena", karat, "18K", new Purity(750), Grams.of("2.37"), null,
                Money.cop("263700"), null);
        Purchase p = Purchase.create(Ids.next(), "C1-000001", branch, null, Ids.next(), Ids.next(), List.of(ring(), chain),
                new Rounding(Rounding.Mode.DOWN, Money.cop("100")), false, Ids.next(), NOW);
        // 1,292,130 + 2.37 × 263,700 (624,969) = 1,917,099 → 1,917,000.
        assertThat(p.total().exact()).isEqualTo(Money.cop("1917099"));
        assertThat(p.paid()).isEqualTo(Money.cop("1917000"));
        assertThat(p.status()).isEqualTo(Purchase.Status.CONFIRMED);

        Purchase voided = p.voided("Error de pesaje", Ids.next(), NOW);
        assertThat(voided.status()).isEqualTo(Purchase.Status.VOIDED);
        assertThatThrownBy(() -> voided.voided("Otra vez", null, NOW)).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> p.voided(" ", null, NOW)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void looseGoldByDefaultAndPiecesOnlyWhenTheyMakeSense() {
        assertThat(ring().goldType()).isEqualTo(PurchaseLine.GoldType.LOOSE);
        assertThat(ring().pieces()).isNull();
        PurchaseLine rings = PurchaseLine.create("Anillos", PurchaseLine.GoldType.SMELTED, 3, karat, "18K", new Purity(750),
                Grams.of("12.4"), new BigDecimal("0.4"), Money.cop("263700"), null);
        assertThat(rings.pieces()).isEqualTo(3);
        assertThatThrownBy(() -> PurchaseLine.create("X", PurchaseLine.GoldType.SMELTED, 0, karat, "18K", new Purity(750),
                Grams.of("1"), null, Money.cop("1000"), null)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void invalidLinesAndPurchasesAreRejected() {
        assertThatThrownBy(() -> PurchaseLine.create("X", karat, "18K", new Purity(750), Grams.of("1"),
                new BigDecimal("1"), Money.cop("1000"), null)).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> Purchase.create(Ids.next(), "C1-1", branch, null, Ids.next(), Ids.next(), List.of(),
                Rounding.NONE, false, null, NOW)).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> Seller.create(Seller.DocumentType.CC, "1020304050", "2o303002", "", true, NOW))
                .isInstanceOf(BusinessRuleException.class);
        assertThat(Seller.create(Seller.DocumentType.CC, "1020304050", "María José O'Neil-Peña", "", true, NOW).name())
                .isEqualTo("María José O'Neil-Peña");
        assertThatThrownBy(() -> Seller.create(Seller.DocumentType.CC, "1.2", "Ana", "", true, NOW))
                .isInstanceOf(BusinessRuleException.class);
        assertThat(Seller.create(Seller.DocumentType.CC, " 1.020.304.050 ", "Ana", null, true, NOW).documentNumber())
                .isEqualTo("1020304050");
    }

    @Test
    void shiftCashCountAndAvailableCash() {
        Shift shift = Shift.open(branch, null, Money.cop("2000000"), Ids.next(), NOW);
        List<CashMovement> movements = List.of(
                CashMovement.of(shift, CashMovement.Type.PURCHASE_PAYMENT, Money.cop("1917000"), Ids.next(), null, null, NOW),
                CashMovement.of(shift, CashMovement.Type.CASH_IN, Money.cop("500000"), null, "Banco", null, NOW));
        assertThat(CashMovement.expectedCash(shift, movements)).isEqualTo(Money.cop("583000"));
        CashMovement.requireCashFor(shift, movements, Money.cop("583000"));
        assertThatThrownBy(() -> CashMovement.requireCashFor(shift, movements, Money.cop("583001")))
                .isInstanceOf(BusinessRuleException.class);

        Shift closed = shift.close(Money.cop("583000"), Money.cop("580000"), null, NOW);
        assertThat(closed.difference()).isEqualByComparingTo("-3000");
        assertThatThrownBy(() -> closed.close(Money.ZERO, Money.ZERO, null, NOW)).isInstanceOf(BusinessRuleException.class);
    }
}
