package co.posgomez.application.gold;

import co.posgomez.application.Page;
import co.posgomez.application.NotFoundException;
import co.posgomez.application.security.AuditLog;
import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.common.Grams;
import co.posgomez.domain.common.Money;
import co.posgomez.domain.common.Purity;
import co.posgomez.domain.gold.BuyRate;
import co.posgomez.domain.gold.Karat;
import co.posgomez.domain.gold.Price;
import co.posgomez.domain.gold.RateCalculator;
import co.posgomez.domain.gold.ReferenceQuote;
import co.posgomez.domain.gold.Settings;
import co.posgomez.domain.security.Permission;
import co.posgomez.domain.security.Scope;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Karats, reference quote and buy rates. Only the owner sets prices; anyone signed in can read them.
 * Rates are company-wide (the same in every branch).
 */
public class RateService {

    private final GoldPorts.KaratRepository karats;
    private final GoldPorts.QuoteRepository quotes;
    private final GoldPorts.BuyRateRepository rates;
    private final SettingsService settings;
    private final AuditLog audit;
    private final Clock clock;

    public RateService(GoldPorts.KaratRepository karats, GoldPorts.QuoteRepository quotes,
                       GoldPorts.BuyRateRepository rates, SettingsService settings, AuditLog audit, Clock clock) {
        this.karats = karats;
        this.quotes = quotes;
        this.rates = rates;
        this.settings = settings;
        this.audit = audit;
        this.clock = clock;
    }

    // ---------- Karats ----------

    public List<Karat> karats() {
        return karats.all();
    }

    public Karat createKarat(Scope who, String code, String name, int purityThousandths, int sortOrder) {
        who.require(Permission.SET_RATES);
        Karat karat = Karat.create(code, name, new Purity(purityThousandths), sortOrder);
        if (karats.byCode(karat.code()).isPresent()) {
            throw new BusinessRuleException("Ya existe la ley " + karat.code());
        }
        karats.save(karat);
        audit.record(who, null, "CREATE_KARAT", "karat", karat.id(), karat.code() + " " + purityThousandths + "‰");
        return karat;
    }

    /** Changing the purity does not touch current rates: they must be recalculated. */
    public Karat updateKarat(Scope who, UUID id, String name, int purityThousandths, boolean active, int sortOrder) {
        who.require(Permission.SET_RATES);
        Karat current = karat(id);
        Karat updated = current.with(name, new Purity(purityThousandths), active, sortOrder);
        karats.save(updated);
        audit.record(who, null, "UPDATE_KARAT", "karat", id, current.code() + ": pureza "
                + current.purity().thousandths() + "‰ → " + purityThousandths + "‰, activa " + active);
        return updated;
    }

    // ---------- Reference quote ----------

    public ReferenceQuote registerMarketQuote(Scope who, BigDecimal usdPerOunce, BigDecimal trm, String source) {
        who.require(Permission.SET_RATES);
        return saveQuote(who, ReferenceQuote.fromMarket(usdPerOunce, trm, source, clock.instant(), who.userId()));
    }

    public ReferenceQuote registerDirectQuote(Scope who, Money fineGramPrice, String source) {
        who.require(Permission.SET_RATES);
        return saveQuote(who, ReferenceQuote.direct(fineGramPrice, source, clock.instant(), who.userId()));
    }

    /** A quote obtained automatically from the market (no user: the audit shows it as the system). */
    public ReferenceQuote registerSystemQuote(ReferenceQuote quote) {
        return saveQuote(null, quote);
    }

    public Optional<ReferenceQuote> latestQuote() {
        return quotes.latest();
    }

    private ReferenceQuote saveQuote(Scope who, ReferenceQuote q) {
        quotes.save(q);
        audit.record(who, null, "REGISTER_QUOTE", "quote", q.id(),
                "Gramo fino " + q.fineGramPrice().amount() + (q.usdPerOunce() == null ? "" : " (USD/oz "
                        + q.usdPerOunce() + ", TRM " + q.trm() + ")") + ", fuente " + q.source());
        return q;
    }

    // ---------- Rates ----------

    /**
     * Calculates the rates of every active karat from a quote, without saving anything,
     * so the owner can review before applying.
     *
     * @param margin null to use the one in the settings
     */
    public List<BuyRate> preview(Scope who, UUID quoteId, BigDecimal margin) {
        who.require(Permission.SET_RATES);
        ReferenceQuote quote = quotes.byId(quoteId)
                .orElseThrow(() -> new NotFoundException("No existe la cotización " + quoteId));
        Settings current = settings.get();
        BigDecimal m = margin == null ? current.buyMargin() : margin;
        if (m.signum() < 0 || m.compareTo(BigDecimal.valueOf(100)) >= 0) {
            throw new BusinessRuleException("El margen debe estar entre 0 y menos de 100 %");
        }
        Instant now = clock.instant();
        return karats.all().stream().filter(Karat::active)
                .map(k -> RateCalculator.autoCalculate(quote, k, m, current.rateRounding(), now, who.userId()))
                .toList();
    }

    /** Calculates and saves the rates of every active karat: they become the current ones. */
    public List<BuyRate> applyAutoCalculation(Scope who, UUID quoteId, BigDecimal margin) {
        List<BuyRate> created = preview(who, quoteId, margin);
        for (BuyRate rate : created) {
            saveRate(who, rate, "Autocálculo margen " + rate.margin() + "%");
        }
        return created;
    }

    /** The owner enters the exact price of a karat; the configured rate rounding is applied. */
    public BuyRate setManual(Scope who, UUID karatId, Money exactPrice, String source) {
        who.require(Permission.SET_RATES);
        karat(karatId);
        BuyRate rate = BuyRate.manual(karatId, exactPrice, settings.get().rateRounding(), source, clock.instant(),
                who.userId());
        saveRate(who, rate, "Manual");
        return rate;
    }

    private void saveRate(Scope who, BuyRate rate, String origin) {
        Optional<BuyRate> previous = rates.current(rate.karatId());
        rates.save(rate);
        audit.record(who, null, "SET_RATE", "buy_rate", rate.id(), karat(rate.karatId()).code() + ": "
                + previous.map(p -> p.price().amount().toPlainString()).orElse("sin tarifa") + " → "
                + rate.price().amount().toPlainString() + " (exacto " + rate.pricePerGram().exact().amount() + "). "
                + origin);
    }

    /** Current rate of each active karat, with its age. */
    public List<CurrentRate> current() {
        Instant now = clock.instant();
        Duration maxAge = settings.get().maxRateAge();
        return karats.all().stream().filter(Karat::active)
                .map(k -> {
                    Optional<BuyRate> rate = rates.current(k.id());
                    boolean expired = rate.isEmpty() || rate.get().age(now).compareTo(maxAge) > 0;
                    return new CurrentRate(k, rate.orElse(null), expired);
                })
                .toList();
    }

    public List<BuyRate> history(UUID karatId, int limit) {
        return history(karatId, 0, limit);
    }

    /** Newest first, a page at a time (up to 500 per page). */
    public List<BuyRate> history(UUID karatId, int page, int size) {
        karat(karatId);
        return rates.history(karatId, Page.of(page, size, 500));
    }

    /**
     * Simulates a purchase: current price per gram × grams, with the total rounding.
     * Fails if the karat has no rate.
     */
    public Quote quote(UUID karatId, Grams grams) {
        Karat karat = karat(karatId);
        BuyRate rate = rates.current(karatId)
                .orElseThrow(() -> new BusinessRuleException("La ley " + karat.code() + " no tiene tarifa"));
        Settings current = settings.get();
        Price total = RateCalculator.purchaseValue(rate, grams, current.totalRounding());
        boolean expired = rate.age(clock.instant()).compareTo(current.maxRateAge()) > 0;
        return new Quote(karat, rate, grams, total, expired);
    }

    private Karat karat(UUID id) {
        return karats.byId(id).orElseThrow(() -> new NotFoundException("No existe la ley " + id));
    }

    /** @param expired no rate, or older than allowed: buying will require authorization */
    public record CurrentRate(Karat karat, BuyRate rate, boolean expired) {
    }

    public record Quote(Karat karat, BuyRate rate, Grams grams, Price total, boolean rateExpired) {
    }
}
