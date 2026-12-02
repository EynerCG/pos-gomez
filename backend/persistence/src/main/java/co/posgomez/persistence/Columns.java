package co.posgomez.persistence;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;

/**
 * Conversions to portable column types (ADR-004): UUID as text, timestamps as UTC milliseconds,
 * percentages as hundredths (12.5 % = 1250) and USD or TRM as thousandths.
 */
public final class Columns {

    private Columns() {
    }

    public static Long millis(Instant instant) {
        return instant == null ? null : instant.toEpochMilli();
    }

    public static Instant instant(Long millis) {
        return millis == null ? null : Instant.ofEpochMilli(millis);
    }

    public static String text(UUID id) {
        return id == null ? null : id.toString();
    }

    public static UUID uuid(String text) {
        return text == null ? null : UUID.fromString(text);
    }

    public static int hundredths(BigDecimal percentage) {
        return percentage.movePointRight(2).setScale(0, RoundingMode.HALF_UP).intValueExact();
    }

    public static BigDecimal fromHundredths(int hundredths) {
        return BigDecimal.valueOf(hundredths, 2);
    }

    public static long thousandths(BigDecimal value) {
        return value.movePointRight(3).setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    public static BigDecimal fromThousandths(long thousandths) {
        return BigDecimal.valueOf(thousandths, 3);
    }
}
