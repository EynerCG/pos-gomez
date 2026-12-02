package co.posgomez.application.sync;

import co.posgomez.application.gold.GoldPorts;
import co.posgomez.application.gold.SettingsService;
import co.posgomez.domain.gold.BuyRate;
import co.posgomez.domain.gold.Karat;
import co.posgomez.domain.gold.Settings;

import java.util.List;

/**
 * What the station downloads from the cloud to buy offline: karats, the current rate of each one and the
 * settings (rounding, maximum rate age, allowed adjustment).
 */
public record StationRates(List<Karat> karats, List<BuyRate> rates, Settings settings) {

    /** On the station: stores what was received. Rates are immutable, so only new ones are added. */
    public static class Apply {

        private final GoldPorts.KaratRepository karats;
        private final GoldPorts.BuyRateRepository rates;
        private final SettingsService settings;

        public Apply(GoldPorts.KaratRepository karats, GoldPorts.BuyRateRepository rates, SettingsService settings) {
            this.karats = karats;
            this.rates = rates;
            this.settings = settings;
        }

        public void apply(StationRates received) {
            received.karats().forEach(karats::save);
            received.rates().stream().filter(r -> !rates.exists(r.id())).forEach(rates::save);
            settings.applyFromCloud(received.settings());
        }
    }
}
