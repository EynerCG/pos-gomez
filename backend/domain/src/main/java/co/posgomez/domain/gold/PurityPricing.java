package co.posgomez.domain.gold;

import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.common.Money;
import co.posgomez.domain.common.Purity;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.Comparator;
import java.util.List;

/**
 * Price per gram for a purity that is not one of the karats, from the current base: between two karats it follows
 * the straight line between their prices; below or above all of them it keeps the price per fine gram of the
 * nearest one. On a karat's own purity it is that karat's price.
 */
public final class PurityPricing {

    /** A karat's purity and its current price per gram. */
    public record Point(Purity purity, Money price) {
    }

    private PurityPricing() {
    }

    public static Money priceFor(Purity purity, List<Point> base) {
        List<Point> points = base.stream().sorted(Comparator.comparingInt(p -> p.purity().thousandths())).toList();
        if (points.isEmpty()) {
            throw new BusinessRuleException("No hay base para calcular el precio de esa pureza");
        }
        int target = purity.thousandths();
        Point below = null;
        Point above = null;
        for (Point p : points) {
            int t = p.purity().thousandths();
            if (t == target) {
                return p.price();
            }
            if (t < target) {
                below = p;
            } else if (above == null) {
                above = p;
            }
        }
        if (below != null && above != null) {
            BigDecimal share = BigDecimal.valueOf(target - below.purity().thousandths())
                    .divide(BigDecimal.valueOf(above.purity().thousandths() - below.purity().thousandths()), MathContext.DECIMAL64);
            BigDecimal step = above.price().amount().subtract(below.price().amount()).multiply(share, MathContext.DECIMAL64);
            return Money.cop(below.price().amount().add(step));
        }
        Point near = below != null ? below : above;
        BigDecimal perThousandth = near.price().amount()
                .divide(BigDecimal.valueOf(near.purity().thousandths()), MathContext.DECIMAL64);
        return Money.cop(perThousandth.multiply(BigDecimal.valueOf(target), MathContext.DECIMAL64));
    }
}
