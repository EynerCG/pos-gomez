package co.posgomez.api.report;

import co.posgomez.application.dashboard.DashboardService;
import co.posgomez.application.report.ReportService;
import co.posgomez.domain.cash.Shift;
import co.posgomez.domain.common.Money;
import co.posgomez.domain.common.WeightUnit;
import co.posgomez.domain.purchase.Purchase;
import co.posgomez.domain.purchase.PurchaseLine;
import co.posgomez.domain.smelting.SmeltingLot;
import org.dhatim.fastexcel.Workbook;
import org.dhatim.fastexcel.Worksheet;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Writes a {@link ReportService.Report} as an .xlsx book with four sheets: Compras, Resumen por ley, Turnos and
 * Lotes. Numbers stay numeric (the accountant can add them up) and dates are in Colombian time.
 */
final class ExcelReport {

    private static final String GRAMS = "#,##0.000";
    private static final String MONEY = "#,##0.00";
    private static final String PERCENT = "0.00";
    private static final String DATE_TIME = "yyyy-mm-dd hh:mm";

    private static final Map<Purchase.Status, String> PURCHASE_STATUS = Map.of(
            Purchase.Status.CONFIRMED, "Confirmada", Purchase.Status.VOIDED, "Anulada");
    private static final Map<PurchaseLine.GoldType, String> GOLD_TYPE = Map.of(
            PurchaseLine.GoldType.LOOSE, "Suelto", PurchaseLine.GoldType.JEWELRY, "Joya", PurchaseLine.GoldType.MINE, "Mina");
    private static final Map<WeightUnit, String> UNIT = Map.of(WeightUnit.GRAM, "Gramos",
            WeightUnit.CASTELLANO, "Castellanos", WeightUnit.TOMIN, "Tomines", WeightUnit.REAL, "Reales",
            WeightUnit.TROY_OUNCE, "Onzas troy");
    private static final Map<Shift.Status, String> SHIFT_STATUS = Map.of(
            Shift.Status.OPEN, "Abierto", Shift.Status.CLOSED, "Cerrado");
    private static final Map<SmeltingLot.Status, String> LOT_STATUS = Map.of(
            SmeltingLot.Status.IN_CRUCIBLE, "En crisol", SmeltingLot.Status.SMELTED, "Fundido",
            SmeltingLot.Status.ASSAYED, "Ensayado", SmeltingLot.Status.SOLD, "Vendido",
            SmeltingLot.Status.CANCELLED, "Anulado");

    private ExcelReport() {
    }

    static void write(ReportService.Report report, OutputStream out) throws IOException {
        Workbook book = new Workbook(out, "pos-gomez", "1.0");
        purchases(book.newWorksheet("Compras"), report.purchases());
        karats(book.newWorksheet("Resumen por ley"), report);
        shifts(book.newWorksheet("Turnos"), report.shifts());
        lots(book.newWorksheet("Lotes"), report.lots());
        book.finish();
    }

    private static void purchases(Worksheet s, List<ReportService.PurchaseRow> rows) {
        header(s, "Fecha", "Comprobante", "Sede", "Estado", "Vendedor", "Documento", "Descripción", "Tipo", "Piezas",
                "Ley", "Peso bruto (g)", "Descuento (g)", "Peso neto (g)", "Oro fino (g)", "Precio tabla ($/g)",
                "Precio pactado ($/g)", "Valor ($)", "Unidad de pesaje", "Peso bruto en esa unidad");
        int r = 1;
        for (ReportService.PurchaseRow row : rows) {
            PurchaseLine l = row.line();
            date(s, r, 0, row.createdAt());
            s.value(r, 1, row.number());
            s.value(r, 2, row.branch());
            s.value(r, 3, PURCHASE_STATUS.get(row.status()));
            s.value(r, 4, row.seller());
            s.value(r, 5, row.sellerDocument());
            s.value(r, 6, l.description());
            s.value(r, 7, GOLD_TYPE.get(l.goldType()));
            if (l.pieces() != null) {
                s.value(r, 8, l.pieces());
            }
            s.value(r, 9, l.karatCode());
            number(s, r, 10, l.grossGrams().value(), GRAMS);
            number(s, r, 11, l.deductionGrams(), GRAMS);
            number(s, r, 12, l.netGrams().value(), GRAMS);
            number(s, r, 13, l.fineGrams().value(), GRAMS);
            money(s, r, 14, l.ratePricePerGram());
            money(s, r, 15, l.pricePerGram());
            money(s, r, 16, l.value());
            s.value(r, 17, UNIT.get(l.weightUnit()));
            number(s, r, 18, l.grossInUnit(), GRAMS);
            r++;
        }
        s.freezePane(0, 1);
    }

    private static void karats(Worksheet s, ReportService.Report report) {
        s.value(0, 0, "Desde");
        s.value(0, 1, report.from().toString());
        s.value(1, 0, "Hasta");
        s.value(1, 1, report.to().toString());
        s.value(2, 0, "Solo compras confirmadas; las anuladas no suman.");
        int h = 4;
        String[] titles = {"Ley", "Tipo", "Líneas", "Peso neto (g)", "Oro fino (g)", "Valor ($)"};
        for (int c = 0; c < titles.length; c++) {
            s.value(h, c, titles[c]);
            s.style(h, c).bold().fillColor("DDDDDD").set();
        }
        int r = h + 1;
        for (ReportService.KaratTotal k : report.karatTotals()) {
            s.value(r, 0, k.karatCode());
            s.value(r, 1, GOLD_TYPE.get(k.goldType()));
            s.value(r, 2, k.lines());
            number(s, r, 3, k.netGrams(), GRAMS);
            number(s, r, 4, k.fineGrams(), GRAMS);
            money(s, r, 5, k.value());
            r++;
        }
        ReportService.Totals t = report.totals();
        r++;
        s.value(r, 0, "Total");
        s.style(r, 0).bold().set();
        number(s, r, 3, t.netGrams(), GRAMS);
        number(s, r, 4, t.fineGrams(), GRAMS);
        money(s, r, 5, t.paid());
        s.value(r + 1, 0, "Compras confirmadas");
        s.value(r + 1, 1, t.purchases());
        s.value(r + 2, 0, "Compras anuladas");
        s.value(r + 2, 1, t.voided());
    }

    private static void shifts(Worksheet s, List<ReportService.ShiftRow> rows) {
        header(s, "Apertura", "Cierre", "Sede", "Estado", "Base ($)", "Esperado ($)", "Contado ($)", "Diferencia ($)");
        int r = 1;
        for (ReportService.ShiftRow row : rows) {
            Shift sh = row.shift();
            date(s, r, 0, sh.openedAt());
            date(s, r, 1, sh.closedAt());
            s.value(r, 2, row.branch());
            s.value(r, 3, SHIFT_STATUS.get(sh.status()));
            money(s, r, 4, sh.openingCash());
            money(s, r, 5, row.expectedCash());
            money(s, r, 6, sh.countedCash());
            number(s, r, 7, sh.difference(), MONEY);
            r++;
        }
        s.freezePane(0, 1);
    }

    private static void lots(Worksheet s, List<ReportService.LotRow> rows) {
        header(s, "Fecha", "Lote", "Sede", "Estado", "Peso que entra (g)", "Fino estimado (g)", "Costo ($)",
                "Grano (g)", "Merma (%)", "Ley ensayada (milésimas)", "Fino (g)", "Comprador", "Recibido ($)",
                "Utilidad ($)");
        int r = 1;
        for (ReportService.LotRow row : rows) {
            SmeltingLot l = row.lot();
            date(s, r, 0, l.createdAt());
            s.value(r, 1, l.number());
            s.value(r, 2, row.branch());
            s.value(r, 3, LOT_STATUS.get(l.status()));
            number(s, r, 4, l.inputNetGrams().value(), GRAMS);
            number(s, r, 5, l.estimatedFineGrams().value(), GRAMS);
            money(s, r, 6, l.cost());
            number(s, r, 7, l.grainGrams() == null ? null : l.grainGrams().value(), GRAMS);
            number(s, r, 8, l.lossPercent(), PERCENT);
            if (l.assayedPurity() != null) {
                s.value(r, 9, l.assayedPurity().thousandths());
            }
            number(s, r, 10, l.fineGrams().value(), GRAMS);
            if (l.sale() != null) {
                s.value(r, 11, l.sale().buyer());
                money(s, r, 12, l.sale().amountReceived());
            }
            number(s, r, 13, l.profit(), MONEY);
            r++;
        }
        s.freezePane(0, 1);
    }

    private static void header(Worksheet s, String... titles) {
        for (int c = 0; c < titles.length; c++) {
            s.value(0, c, titles[c]);
            s.style(0, c).bold().fillColor("DDDDDD").set();
            s.width(c, Math.max(12, titles[c].length() + 2));
        }
    }

    private static void date(Worksheet s, int r, int c, Instant at) {
        if (at != null) {
            s.value(r, c, LocalDateTime.ofInstant(at, DashboardService.COLOMBIA));
            s.style(r, c).format(DATE_TIME).set();
        }
    }

    private static void money(Worksheet s, int r, int c, Money m) {
        number(s, r, c, m == null ? null : m.amount(), MONEY);
    }

    private static void number(Worksheet s, int r, int c, BigDecimal value, String format) {
        if (value != null) {
            s.value(r, c, value);
            s.style(r, c).format(format).set();
        }
    }
}
