package co.posgomez.server.gold;

import co.posgomez.api.gold.GoldViews;
import co.posgomez.application.gold.RateService;
import co.posgomez.application.gold.SettingsService;
import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.common.Money;
import co.posgomez.domain.gold.Karat;
import co.posgomez.domain.gold.ReferenceQuote;
import co.posgomez.domain.security.Scope;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Changes to karats, quotes, rates and settings. Only in the cloud: the station does not set prices offline
 * (it receives them on sync). Permissions are applied by the services.
 */
@RestController
@RequestMapping("/api")
class GoldAdminController {

    private final RateService rates;
    private final SettingsService settings;

    GoldAdminController(RateService rates, SettingsService settings) {
        this.rates = rates;
        this.settings = settings;
    }

    @PostMapping("/gold/karats")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    Karat createKarat(Scope who, @Valid @RequestBody KaratBody body) {
        return rates.createKarat(who, body.code(), body.name(), body.purityThousandths(), body.sortOrder());
    }

    @PutMapping("/gold/karats/{id}")
    @Transactional
    Karat updateKarat(Scope who, @PathVariable UUID id, @Valid @RequestBody KaratBody body) {
        return rates.updateKarat(who, id, body.name(), body.purityThousandths(), body.active() == null || body.active(),
                body.sortOrder());
    }

    /** Send USD per ounce and TRM, or the fine gram price in pesos directly. */
    @PostMapping("/gold/quotes")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    ReferenceQuote registerQuote(Scope who, @Valid @RequestBody QuoteBody body) {
        if (body.fineGramPrice() != null) {
            return rates.registerDirectQuote(who, Money.cop(body.fineGramPrice()), body.source());
        }
        if (body.usdPerOunce() == null || body.trm() == null) {
            throw new BusinessRuleException("Envía el precio del gramo fino, o el precio por onza (USD) y la TRM");
        }
        return rates.registerMarketQuote(who, body.usdPerOunce(), body.trm(), body.source());
    }

    /** Calculates without saving, to review before applying. */
    @PostMapping("/gold/rates/preview")
    @Transactional(readOnly = true)
    List<GoldViews.RateView> preview(Scope who, @Valid @RequestBody AutoCalculationBody body) {
        return rates.preview(who, body.quoteId(), body.margin()).stream().map(GoldViews.RateView::of).toList();
    }

    @PostMapping("/gold/rates/auto-calculate")
    @Transactional
    List<GoldViews.RateView> autoCalculate(Scope who, @Valid @RequestBody AutoCalculationBody body) {
        return rates.applyAutoCalculation(who, body.quoteId(), body.margin()).stream()
                .map(GoldViews.RateView::of).toList();
    }

    @PutMapping("/gold/rates/{karatId}")
    @Transactional
    GoldViews.RateView setManual(Scope who, @PathVariable UUID karatId, @Valid @RequestBody ManualRateBody body) {
        return GoldViews.RateView.of(rates.setManual(who, karatId, Money.cop(body.pricePerGram()), body.source()));
    }

    @PutMapping("/settings")
    @Transactional
    GoldViews.SettingsView updateSettings(Scope who, @Valid @RequestBody GoldViews.SettingsView body) {
        return GoldViews.SettingsView.of(settings.update(who, body.toDomain(Instant.now())));
    }

    record KaratBody(@NotBlank String code, @NotBlank String name, @Min(1) @Max(1000) int purityThousandths,
                     int sortOrder, Boolean active) {
    }

    record QuoteBody(@Positive BigDecimal usdPerOunce, @Positive BigDecimal trm, @Positive BigDecimal fineGramPrice,
                     String source) {
    }

    /** @param margin null to use the one in the settings */
    record AutoCalculationBody(@NotNull UUID quoteId, BigDecimal margin) {
    }

    record ManualRateBody(@NotNull @Positive BigDecimal pricePerGram, String source) {
    }
}
