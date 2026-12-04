package co.posgomez.api.gold;

import co.posgomez.application.gold.GoldPorts;
import co.posgomez.application.gold.RateService;
import co.posgomez.application.gold.SettingsService;
import co.posgomez.application.security.AuditLog;
import co.posgomez.domain.common.Grams;
import co.posgomez.domain.gold.Karat;
import co.posgomez.domain.gold.ReferenceQuote;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.UUID;

/**
 * Queries of karats, rates and settings. The same in the cloud and on the station (on the station they answer
 * with what was last downloaded from the cloud). Any signed-in user can read them.
 */
@RestController
@RequestMapping("/api")
class GoldQueriesController {

    private final RateService rates;
    private final SettingsService settings;

    GoldQueriesController(RateService rates, SettingsService settings) {
        this.rates = rates;
        this.settings = settings;
    }

    @GetMapping("/gold/karats")
    @Transactional(readOnly = true)
    List<Karat> karats() {
        return rates.karats();
    }

    /** Current rate of each active karat; {@code expired} means buying must ask for authorization. */
    @GetMapping("/gold/rates")
    @Transactional(readOnly = true)
    List<GoldViews.CurrentRateView> current() {
        co.posgomez.domain.gold.WeightEquivalences weights = settings.get().weights();
        return rates.current().stream().map(c -> GoldViews.CurrentRateView.of(c, weights)).toList();
    }

    @GetMapping("/gold/rates/{karatId}/history")
    @Transactional(readOnly = true)
    List<GoldViews.RateView> history(@PathVariable UUID karatId, @RequestParam(defaultValue = "50") int limit,
                                     @RequestParam(defaultValue = "0") int page) {
        return rates.history(karatId, page, limit).stream().map(GoldViews.RateView::of).toList();
    }

    @GetMapping("/gold/quotes/latest")
    @Transactional(readOnly = true)
    ResponseEntity<ReferenceQuote> latestQuote() {
        return ResponseEntity.of(rates.latestQuote());
    }

    /**
     * Simulator: how much would be paid for a weight of gold of a karat (exact and rounded).
     *
     * @param grams weight in {@code unit}
     * @param unit  GRAM (default), CASTELLANO, TOMIN, REAL, GRAIN or TROY_OUNCE
     */
    @GetMapping("/gold/simulate")
    @Transactional(readOnly = true)
    GoldViews.QuoteView simulate(@RequestParam UUID karatId, @RequestParam BigDecimal grams,
                                 @RequestParam(required = false) co.posgomez.domain.common.WeightUnit unit) {
        Grams weight = settings.get().weights().toGrams(grams, unit);
        return GoldViews.QuoteView.of(rates.quote(karatId, weight));
    }

    /** Equivalences of the traditional units and a weight broken down into castellanos and tomines. */
    @GetMapping("/gold/weights")
    @Transactional(readOnly = true)
    GoldViews.WeightConversionView weights(@RequestParam(required = false) BigDecimal quantity,
                                           @RequestParam(required = false) co.posgomez.domain.common.WeightUnit unit) {
        return GoldViews.WeightConversionView.of(settings.get().weights(), quantity, unit);
    }

    @GetMapping("/settings")
    @Transactional(readOnly = true)
    GoldViews.SettingsView settings() {
        return GoldViews.SettingsView.of(settings.get());
    }

    /** Gold use cases (used by the cloud and the station). */
    @Configuration
    static class GoldUseCases {

        @Bean
        SettingsService settingsService(GoldPorts.SettingsRepository repository, AuditLog audit, Clock clock) {
            return new SettingsService(repository, audit, clock);
        }

        @Bean
        RateService rateService(GoldPorts.KaratRepository karats, GoldPorts.QuoteRepository quotes,
                                GoldPorts.BuyRateRepository rates, SettingsService settings, AuditLog audit,
                                Clock clock) {
            return new RateService(karats, quotes, rates, settings, audit, clock);
        }
    }
}
