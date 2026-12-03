package co.posgomez.domain.gold;

import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.common.Grams;
import co.posgomez.domain.common.Money;
import co.posgomez.domain.common.Purity;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RateCalculatorTest {

    private static final Instant NOW = Instant.parse("2026-12-01T15:00:00Z");
    private final Karat k18 = Karat.create("18K", "Oro 18 kilates", new Purity(750), 4);

    @Test
    void fineGramFromTheMarket() {
        // Real data observed: 3,615.5 USD/oz with TRM 3,437.49.
        // 3,615.5 × 3,437.49 ÷ 31.1034768 = 399,577.36 (Jeloda showed 399,577 rounded to the peso).
        ReferenceQuote q = ReferenceQuote.fromMarket(new BigDecimal("3615.5"), new BigDecimal("3437.49"), "Mercado",
                NOW, null);
        assertThat(q.fineGramPrice()).isEqualTo(Money.cop("399577.36"));
    }

    @Test
    void exactPriceOfAKaratWithMargin() {
        Money exact = RateCalculator.exactPricePerGram(Money.cop("399577.38"), k18, new BigDecimal("12"));
        // 399,577.38 × 0.750 × 0.88 = 263,721.07
        assertThat(exact).isEqualTo(Money.cop("263721.07"));
        assertThat(RateCalculator.exactPricePerGram(Money.cop("399577.38"), k18, BigDecimal.ZERO))
                .isEqualTo(Money.cop("299683.04"));
    }

    @Test
    void roundingDownUpOrExact() {
        Money exact = Money.cop("1152459.98");
        assertThat(Rounding.NONE.apply(exact)).isEqualTo(exact);
        assertThat(new Rounding(Rounding.Mode.DOWN, Money.cop("100")).apply(exact)).isEqualTo(Money.cop("1152400"));
        assertThat(new Rounding(Rounding.Mode.UP, Money.cop("100")).apply(exact)).isEqualTo(Money.cop("1152500"));
        assertThat(new Rounding(Rounding.Mode.DOWN, Money.cop("50")).apply(exact)).isEqualTo(Money.cop("1152450"));
        // An amount that is already a multiple does not change in either direction.
        assertThat(new Rounding(Rounding.Mode.UP, Money.cop("100")).apply(Money.cop("5000"))).isEqualTo(Money.cop("5000"));
        assertThat(new Rounding(Rounding.Mode.DOWN, Money.cop("100")).price(exact).difference())
                .isEqualByComparingTo("-59.98");
    }

    @Test
    void purchaseValueWithExactAndRoundedPrice() {
        BuyRate rate = BuyRate.manual(k18.id(), Money.cop("263720.82"), Rounding.NONE, null, NOW, null);
        Price total = RateCalculator.purchaseValue(rate, Grams.of("4.37"), new Rounding(Rounding.Mode.DOWN, Money.cop("100")));
        assertThat(total.exact()).isEqualTo(Money.cop("1152459.98"));
        assertThat(total.rounded()).isEqualTo(Money.cop("1152400"));
    }

    @Test
    void autoCalculationKeepsExactAndRounded() {
        ReferenceQuote q = ReferenceQuote.direct(Money.cop("399577.38"), "Manual", NOW, null);
        BuyRate rate = RateCalculator.autoCalculate(q, k18, new BigDecimal("12"),
                new Rounding(Rounding.Mode.UP, Money.cop("100")), NOW, null);
        assertThat(rate.pricePerGram().exact()).isEqualTo(Money.cop("263721.07"));
        assertThat(rate.price()).isEqualTo(Money.cop("263800"));
        assertThat(rate.quoteId()).isEqualTo(q.id());
    }

    @Test
    void validations() {
        assertThatThrownBy(() -> new Rounding(Rounding.Mode.DOWN, Money.ZERO)).isInstanceOf(BusinessRuleException.class);
        Settings base = Settings.defaults(NOW);
        assertThatThrownBy(() -> new Settings(base.rateRounding(), base.totalRounding(), new BigDecimal("100"),
                base.maxRateAge(), base.maxAdjustment(), base.smeltingLossTolerance(), base.company(), null, 3, null, false, NOW))
                .isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> ReferenceQuote.fromMarket(BigDecimal.ZERO, BigDecimal.ONE, null, NOW, null))
                .isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> Money.cop("-1")).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> Grams.of("0")).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> new Purity(1001)).isInstanceOf(BusinessRuleException.class);
    }
}
