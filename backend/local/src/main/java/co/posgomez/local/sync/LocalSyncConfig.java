package co.posgomez.local.sync;

import co.posgomez.application.gold.GoldPorts;
import co.posgomez.application.gold.SettingsService;
import co.posgomez.application.security.SecurityPorts;
import co.posgomez.application.sync.ApplyOrganization;
import co.posgomez.application.sync.StationRates;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.Scheduled;

import java.time.Clock;

@Configuration
class LocalSyncConfig {

    @Bean
    ApplyOrganization applyOrganization(SecurityPorts.BranchRepository branches, SecurityPorts.UserRepository users,
                                        Clock clock) {
        return new ApplyOrganization(branches, users, clock);
    }

    @Bean
    StationRates.Apply applyRates(GoldPorts.KaratRepository karats, GoldPorts.BuyRateRepository rates,
                                  SettingsService settings) {
        return new StationRates.Apply(karats, rates, settings);
    }

    /** Automatic cycle. Disabled in tests with pos.sync.enabled=false. */
    @Configuration
    @ConditionalOnProperty(name = "pos.sync.enabled", havingValue = "true", matchIfMissing = true)
    static class AutomaticCycle {

        private final Synchronizer synchronizer;

        AutomaticCycle(Synchronizer synchronizer) {
            this.synchronizer = synchronizer;
        }

        @Scheduled(initialDelayString = "${pos.sync.initial-delay-ms:3000}",
                fixedDelayString = "${pos.sync.interval-ms:10000}")
        void run() {
            synchronizer.sync();
        }
    }
}
