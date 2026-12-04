package co.posgomez.domain.gold;

import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.common.Money;
import co.posgomez.domain.common.Purity;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PurityPricingTest {

    private final List<PurityPricing.Point> base = List.of(
            new PurityPricing.Point(new Purity(750), Money.cop("300000")),
            new PurityPricing.Point(new Purity(585), Money.cop("234000")));

    private BigDecimal price(int purity) {
        return PurityPricing.priceFor(new Purity(purity), base).amount();
    }

    @Test
    void aKaratKeepsItsOwnPrice() {
        assertThat(price(750)).isEqualByComparingTo("300000");
    }

    @Test
    void betweenTwoKaratsTheLineJoiningThem() {
        // 650 is 65 of the 165 thousandths from 585 to 750: 234,000 + 65/165 × 66,000 = 260,000.
        assertThat(price(650)).isEqualByComparingTo("260000");
    }

    @Test
    void outsideTheBaseProportionalToTheNearestKarat() {
        assertThat(price(900)).isEqualByComparingTo("360000");
        assertThat(price(500)).isEqualByComparingTo("200000");
    }

    @Test
    void withoutBaseThereIsNoPrice() {
        assertThatThrownBy(() -> PurityPricing.priceFor(new Purity(650), List.of()))
                .isInstanceOf(BusinessRuleException.class);
    }
}
