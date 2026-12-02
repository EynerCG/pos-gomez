package co.posgomez.api.report;

import co.posgomez.api.purchase.PurchaseViews;
import co.posgomez.application.purchase.PurchasePorts;
import co.posgomez.application.report.ReportService;
import co.posgomez.application.security.SecurityPorts;
import co.posgomez.application.smelting.SmeltingService;
import co.posgomez.domain.purchase.Purchase;
import co.posgomez.domain.purchase.PurchaseLine;
import co.posgomez.domain.security.Scope;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Reports by date range (Colombian time, both days included). The same in the cloud (the owner sees every branch)
 * and on the station (its branch, with local data, even offline).
 */
@RestController
@RequestMapping("/api/reports")
class ReportController {

    static final MediaType XLSX = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final ReportService reports;

    ReportController(ReportService reports) {
        this.reports = reports;
    }

    /** @param branchId only for the owner; empty for every branch */
    @GetMapping("/summary")
    @Transactional(readOnly = true)
    ReportView summary(Scope who, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                       @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                       @RequestParam(required = false) UUID branchId) {
        return ReportView.of(reports.build(who, from, to, branchId));
    }

    /** The same report as an Excel book (Compras, Resumen por ley, Turnos, Lotes). */
    @GetMapping("/export.xlsx")
    @Transactional(readOnly = true)
    ResponseEntity<byte[]> export(Scope who, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                  @RequestParam(required = false) UUID branchId) {
        ReportService.Report report = reports.build(who, from, to, branchId);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            ExcelReport.write(report, out);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        String name = "reporte-compras-" + from + "-a-" + to + ".xlsx";
        return ResponseEntity.ok().contentType(XLSX)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString())
                .body(out.toByteArray());
    }

    record PurchaseRowView(Instant createdAt, String number, String branch, Purchase.Status status, String seller,
                           String sellerDocument, PurchaseViews.LineView line) {
    }

    record KaratTotalView(String karatCode, PurchaseLine.GoldType goldType, int lines, BigDecimal netGrams,
                          BigDecimal fineGrams, BigDecimal value) {
    }

    record TotalsView(int purchases, int voided, BigDecimal netGrams, BigDecimal fineGrams, BigDecimal paid) {
    }

    record ShiftRowView(UUID id, String branch, String status, BigDecimal openingCash, Instant openedAt,
                        BigDecimal expectedCash, BigDecimal countedCash, BigDecimal difference, Instant closedAt) {
    }

    record LotRowView(UUID id, String number, String branch, String status, Instant createdAt, BigDecimal inputNetGrams,
                      BigDecimal cost, BigDecimal grainGrams, BigDecimal lossPercent, BigDecimal fineGrams,
                      BigDecimal profit) {
    }

    record ReportView(LocalDate from, LocalDate to, UUID branchId, TotalsView totals, List<KaratTotalView> karatTotals,
                      List<PurchaseRowView> purchases, List<ShiftRowView> shifts, List<LotRowView> lots) {
        static ReportView of(ReportService.Report r) {
            ReportService.Totals t = r.totals();
            return new ReportView(r.from(), r.to(), r.branchId(),
                    new TotalsView(t.purchases(), t.voided(), t.netGrams(), t.fineGrams(), t.paid().amount()),
                    r.karatTotals().stream().map(k -> new KaratTotalView(k.karatCode(), k.goldType(), k.lines(),
                            k.netGrams(), k.fineGrams(), k.value().amount())).toList(),
                    r.purchases().stream().map(p -> new PurchaseRowView(p.createdAt(), p.number(), p.branch(), p.status(),
                            p.seller(), p.sellerDocument(), PurchaseViews.LineView.of(p.line()))).toList(),
                    r.shifts().stream().map(s -> new ShiftRowView(s.shift().id(), s.branch(), s.shift().status().name(),
                            s.shift().openingCash().amount(), s.shift().openedAt(),
                            s.expectedCash() == null ? null : s.expectedCash().amount(),
                            s.shift().countedCash() == null ? null : s.shift().countedCash().amount(),
                            s.shift().difference(), s.shift().closedAt())).toList(),
                    r.lots().stream().map(l -> new LotRowView(l.lot().id(), l.lot().number(), l.branch(),
                            l.lot().status().name(), l.lot().createdAt(), l.lot().inputNetGrams().value(),
                            l.lot().cost().amount(), l.lot().grainGrams() == null ? null : l.lot().grainGrams().value(),
                            l.lot().lossPercent(), l.lot().fineGrams().value(), l.lot().profit())).toList());
        }
    }

    @Configuration
    static class ReportUseCases {

        @Bean
        ReportService reportService(PurchasePorts.PurchaseRepository purchases, PurchasePorts.SellerRepository sellers,
                                    PurchasePorts.ShiftRepository shifts, PurchasePorts.CashMovementRepository cash,
                                    SmeltingService.SmeltingRepository lots, SecurityPorts.BranchRepository branches) {
            return new ReportService(purchases, sellers, shifts, cash, lots, branches);
        }
    }
}
