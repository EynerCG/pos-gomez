package co.posgomez.domain.gold;

import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.common.Money;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * Company settings used by rates and purchases. Only the owner changes them.
 *
 * @param rateRounding          rounding of each rate's price per gram
 * @param totalRounding         rounding of the total paid in a purchase
 * @param buyMargin             percentage discounted from the gold value when auto-calculating rates (0 is valid)
 * @param maxRateAge            maximum age of a rate before buying requires authorization
 * @param maxAdjustment         percentage an admin can raise or lower a price without authorization
 * @param smeltingLossTolerance acceptable loss percentage when smelting
 * @param receiptFormat         default receipt format
 * @param weightDecimals        decimals of the weights printed on the receipt (2 or 3)
 * @param weights               grams in a castellano, a tomín and a real; null means the Banco de la República values
 * @param yearlyNumbering       purchase receipts restart every year (C1-2027-000001) instead of one continuous
 *                              series (C1-004521); off by default
 */
public record Settings(Rounding rateRounding, Rounding totalRounding, BigDecimal buyMargin, Duration maxRateAge,
                       BigDecimal maxAdjustment, BigDecimal smeltingLossTolerance, CompanyInfo company,
                       ReceiptFormat receiptFormat, int weightDecimals, WeightEquivalences weights,
                       boolean yearlyNumbering, Instant updatedAt) {

    public enum ReceiptFormat {
        /** 80 mm thermal ticket. */
        TICKET_80MM,
        A4
    }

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
        receiptFormat = receiptFormat == null ? ReceiptFormat.TICKET_80MM : receiptFormat;
        weights = weights == null ? WeightEquivalences.BANCO_DE_LA_REPUBLICA : weights;
        if (weightDecimals < 2 || weightDecimals > 3) {
            throw new BusinessRuleException("Los decimales del peso en el comprobante deben ser 2 o 3");
        }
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
                new BigDecimal("1.5"), new CompanyInfo("", "", "", ""), ReceiptFormat.TICKET_80MM, 3,
                WeightEquivalences.BANCO_DE_LA_REPUBLICA, false, now);
    }

    private static void percentage(BigDecimal value, String name, boolean allowsHundred) {
        BigDecimal hundred = BigDecimal.valueOf(100);
        if (value == null || value.signum() < 0 || value.compareTo(hundred) > 0
                || (!allowsHundred && value.compareTo(hundred) == 0)) {
            throw new BusinessRuleException(name + " debe estar entre 0 y " + (allowsHundred ? "100" : "menos de 100") + " %");
        }
    }
}
