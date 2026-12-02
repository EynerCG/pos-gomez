package co.posgomez.domain.gold;

import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.common.Money;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * Company settings used by rates and purchases. Only the owner changes them.
 * Repurchase and compliance parameters are added in their milestones (5 and 8).
 *
 * @param rateRounding          rounding of each rate's price per gram
 * @param totalRounding         rounding of the total paid in a purchase
 * @param buyMargin             percentage discounted from the gold value when auto-calculating rates (0 is valid)
 * @param maxRateAge            maximum age of a rate before buying requires authorization
 * @param maxAdjustment         percentage an admin can raise or lower a price without authorization
 * @param smeltingLossTolerance acceptable loss percentage when smelting
 */
public record Settings(Rounding rateRounding, Rounding totalRounding, BigDecimal buyMargin, Duration maxRateAge,
                       BigDecimal maxAdjustment, BigDecimal smeltingLossTolerance, CompanyInfo company,
                       Instant updatedAt) {

    /** Data printed on receipts. */
    public record CompanyInfo(String name, String taxId, String address, String phone) {
        public CompanyInfo {
            name = clean(name);
            taxId = clean(taxId);
            address = clean(address);
            phone = clean(phone);
        }

        private static String clean(String s) {
            return s == null ? "" : s.strip();
        }
    }

    public Settings {
        Objects.requireNonNull(rateRounding, "rateRounding");
        Objects.requireNonNull(totalRounding, "totalRounding");
        Objects.requireNonNull(maxRateAge, "maxRateAge");
        Objects.requireNonNull(company, "company");
        Objects.requireNonNull(updatedAt, "updatedAt");
        percentage(buyMargin, "El margen de compra", false);
        percentage(maxAdjustment, "El ajuste máximo", true);
        percentage(smeltingLossTolerance, "La merma tolerada", true);
        if (maxRateAge.isNegative() || maxRateAge.isZero()) {
            throw new BusinessRuleException("La antigüedad máxima de la tarifa debe ser mayor a 0");
        }
    }

    /** Values a new company starts with. */
    public static Settings defaults(Instant now) {
        Rounding hundred = new Rounding(Rounding.Mode.DOWN, Money.cop("100"));
        return new Settings(hundred, hundred, new BigDecimal("12"), Duration.ofHours(24), new BigDecimal("3"),
                new BigDecimal("1.5"), new CompanyInfo("", "", "", ""), now);
    }

    private static void percentage(BigDecimal value, String name, boolean allowsHundred) {
        BigDecimal hundred = BigDecimal.valueOf(100);
        if (value == null || value.signum() < 0 || value.compareTo(hundred) > 0
                || (!allowsHundred && value.compareTo(hundred) == 0)) {
            throw new BusinessRuleException(name + " debe estar entre 0 y " + (allowsHundred ? "100" : "menos de 100") + " %");
        }
    }
}
