package co.posgomez.application.gold;

import co.posgomez.application.security.AuditLog;
import co.posgomez.domain.gold.Settings;
import co.posgomez.domain.security.Permission;
import co.posgomez.domain.security.Scope;

import java.time.Clock;

/** Company settings. If they were never saved, the defaults are used. */
public class SettingsService {

    private final GoldPorts.SettingsRepository repository;
    private final AuditLog audit;
    private final Clock clock;

    public SettingsService(GoldPorts.SettingsRepository repository, AuditLog audit, Clock clock) {
        this.repository = repository;
        this.audit = audit;
        this.clock = clock;
    }

    public Settings get() {
        return repository.get().orElseGet(() -> Settings.defaults(clock.instant()));
    }

    public Settings update(Scope who, Settings next) {
        who.require(Permission.MANAGE_SYSTEM);
        Settings previous = get();
        Settings saved = new Settings(next.rateRounding(), next.totalRounding(), next.buyMargin(), next.maxRateAge(),
                next.maxAdjustment(), next.smeltingLossTolerance(), next.company(), next.receiptFormat(),
                next.weightDecimals(), next.weights(), next.yearlyNumbering(), clock.instant());
        repository.save(saved);
        audit.record(who, null, "UPDATE_SETTINGS", "settings", null,
                "Antes: " + summary(previous) + " | Ahora: " + summary(saved));
        return saved;
    }

    /** On the station: stores the settings received from the cloud. */
    public void applyFromCloud(Settings fromCloud) {
        repository.save(fromCloud);
    }

    private static String summary(Settings s) {
        return "redondeo tarifa " + s.rateRounding().mode() + " " + s.rateRounding().multiple().amount()
                + ", redondeo total " + s.totalRounding().mode() + " " + s.totalRounding().multiple().amount()
                + ", margen " + s.buyMargin() + "%, antigüedad " + s.maxRateAge()
                + ", ajuste " + s.maxAdjustment() + "%, merma " + s.smeltingLossTolerance() + "%"
                + ", comprobante " + s.receiptFormat() + " con " + s.weightDecimals() + " decimales; castellano "
                + s.weights().castellanoGrams() + " g, tomín " + s.weights().tominGrams() + " g, real "
                + s.weights().realGrams() + " g, grano " + s.weights().grainGrams() + " g; numeración " + (s.yearlyNumbering() ? "por año" : "continua");
    }
}
