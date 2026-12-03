package co.posgomez.application.purchase;

import co.posgomez.application.dashboard.DashboardService;

import java.time.Clock;
import java.time.LocalDate;

/**
 * Series of purchase receipt numbers of a station. Continuous: C1-000001, C1-000002…; yearly (optional in the
 * settings): C1-2027-000001, and on January 1 (Colombian time) it starts again at 000001. Each series has its own
 * counter, so turning the option on or off never repeats a number.
 */
public final class ReceiptSeries {

    private ReceiptSeries() {
    }

    /** Counter key and number prefix: "C1" or "C1-2027". */
    public static String of(String prefix, boolean yearly, Clock clock) {
        return yearly ? prefix + "-" + LocalDate.now(clock.withZone(DashboardService.COLOMBIA)).getYear() : prefix;
    }

    /** "C1-2027" and 1 → "C1-2027-000001". */
    public static String number(String series, long sequence) {
        return series + "-" + String.format("%06d", sequence);
    }
}
