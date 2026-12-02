package co.posgomez.domain.common;

import java.math.BigDecimal;

/** Metal purity in thousandths: 999 = 24K gold, 750 = 18K, 585 = 14K. */
public record Purity(int thousandths) {

    public Purity {
        if (thousandths < 1 || thousandths > 1000) {
            throw new BusinessRuleException("La pureza debe estar entre 1 y 1000 milésimas");
        }
    }

    /** Fraction of pure metal: 750 thousandths = 0.750. */
    public BigDecimal factor() {
        return BigDecimal.valueOf(thousandths, 3);
    }
}
