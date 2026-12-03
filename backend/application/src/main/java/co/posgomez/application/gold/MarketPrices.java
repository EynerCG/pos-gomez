package co.posgomez.application.gold;

import co.posgomez.domain.gold.ReferenceQuote;
import co.posgomez.domain.security.Permission;
import co.posgomez.domain.security.Scope;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Our own market price service: it asks several public sources for the international gold price (USD per troy
 * ounce) and the official TRM, checks that they make sense and registers the reference quote in the cloud.
 * Stations receive it on sync like any other quote. Buy rates are not changed automatically: the owner reviews
 * the new quote and applies it (preview and apply), as with a manual quote.
 * <p>
 * Checks before registering:
 * <ul>
 *   <li>At least one gold source and the TRM answered.</li>
 *   <li>When two or more gold sources answer, they differ by at most {@link #MAX_DISAGREEMENT_PERCENT} %; the
 *       median is used.</li>
 *   <li>The new fine gram price moved at most {@link #MAX_JUMP_PERCENT} % from the last market quote. A larger
 *       jump is more likely a source error than the market, so a person must confirm it by hand.</li>
 * </ul>
 * If a check fails nothing is registered and the reason is shown; the manual quote always keeps working.
 */
public class MarketPrices {

    public static final BigDecimal MAX_DISAGREEMENT_PERCENT = new BigDecimal("2");
    public static final BigDecimal MAX_JUMP_PERCENT = new BigDecimal("15");
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    /** A source of the international gold price. Any exception means "not available now". */
    public interface GoldSource {
        String name();

        BigDecimal usdPerOunce() throws Exception;
    }

    /** A source of the TRM (Colombian official exchange rate). */
    public interface TrmSource {
        String name();

        Trm trm() throws Exception;
    }

    /** @param validOn day the TRM applies to */
    public record Trm(BigDecimal value, LocalDate validOn) {
    }

    /** What a source answered: a value, or the error. */
    public record Reading(String source, BigDecimal value, String error) {
    }

    /**
     * @param quote       the registered reference quote; null if a check failed
     * @param usdPerOunce price used (median of the gold sources); null if none answered
     * @param problem     why nothing was registered; null when it was
     */
    public record Check(Instant at, List<Reading> gold, Reading trm, BigDecimal usdPerOunce, ReferenceQuote quote,
                         String problem) {
        public boolean registered() {
            return quote != null;
        }
    }

    private final List<GoldSource> goldSources;
    private final TrmSource trmSource;
    private final RateService rates;
    private final Clock clock;
    private final AtomicReference<Check> last = new AtomicReference<>();

    public MarketPrices(List<GoldSource> goldSources, TrmSource trmSource, RateService rates, Clock clock) {
        this.goldSources = List.copyOf(goldSources);
        this.trmSource = trmSource;
        this.rates = rates;
        this.clock = clock;
    }

    /** Asked by the owner from the rates screen. */
    public Check refresh(Scope who) {
        who.require(Permission.SET_RATES);
        return refreshAutomatically();
    }

    /** Called by the scheduler (no user): the quote is registered by the system. */
    public Check refreshAutomatically() {
        Instant now = clock.instant();
        List<Reading> gold = new ArrayList<>();
        for (GoldSource s : goldSources) {
            gold.add(read(s.name(), s::usdPerOunce));
        }
        Reading trm = read(trmSource.name(), () -> trmSource.trm().value());
        List<BigDecimal> prices = gold.stream().map(Reading::value).filter(v -> v != null).sorted().toList();
        BigDecimal usd = prices.isEmpty() ? null : median(prices);
        String problem = check(prices, trm);
        ReferenceQuote quote = null;
        if (problem == null) {
            ReferenceQuote candidate = ReferenceQuote.fromMarket(usd, trm.value(), sourceText(gold, trm), now, null);
            problem = jump(candidate);
            if (problem == null) {
                quote = rates.registerSystemQuote(candidate);
            }
        }
        Check result = new Check(now, gold, trm, usd, quote, problem);
        last.set(result);
        return result;
    }

    /**
     * True when there is no quote or the latest one is older than {@code maxAge}. A sleeping server (Render's free
     * plan) misses its scheduled checks, so it asks again when it wakes up.
     */
    public boolean stale(Duration maxAge) {
        return rates.latestQuote().map(q -> q.quotedAt().isBefore(clock.instant().minus(maxAge))).orElse(true);
    }

    /** Last attempt since the cloud started; null if none yet. */
    public Check last(Scope who) {
        who.require(Permission.SET_RATES);
        return last.get();
    }

    private static String check(List<BigDecimal> prices, Reading trm) {
        if (prices.isEmpty()) {
            return "Ninguna fuente del precio del oro respondió";
        }
        if (trm.value() == null) {
            return "No se pudo consultar la TRM";
        }
        BigDecimal min = prices.getFirst();
        BigDecimal max = prices.getLast();
        BigDecimal spread = max.subtract(min).multiply(HUNDRED).divide(min, 2, RoundingMode.HALF_UP);
        if (spread.compareTo(MAX_DISAGREEMENT_PERCENT) > 0) {
            return "Las fuentes del precio del oro no coinciden (diferencia de " + spread + " %)";
        }
        return null;
    }

    private String jump(ReferenceQuote candidate) {
        return rates.latestQuote().filter(q -> q.usdPerOunce() != null).map(previous -> {
            BigDecimal change = candidate.fineGramPrice().amount().subtract(previous.fineGramPrice().amount()).abs()
                    .multiply(HUNDRED).divide(previous.fineGramPrice().amount(), 2, RoundingMode.HALF_UP);
            return change.compareTo(MAX_JUMP_PERCENT) > 0
                    ? "El precio cambió " + change + " % frente a la referencia anterior: regístralo a mano si es correcto"
                    : null;
        }).orElse(null);
    }

    private static BigDecimal median(List<BigDecimal> sorted) {
        int n = sorted.size();
        return n % 2 == 1 ? sorted.get(n / 2)
                : sorted.get(n / 2 - 1).add(sorted.get(n / 2)).divide(BigDecimal.TWO, MathContext.DECIMAL64);
    }

    private static String sourceText(List<Reading> gold, Reading trm) {
        String sources = gold.stream().filter(r -> r.value() != null).map(Reading::source)
                .sorted(Comparator.naturalOrder()).reduce((a, b) -> a + ", " + b).orElse("");
        return "Automático: " + sources + " y TRM " + trm.source();
    }

    private interface Call {
        BigDecimal get() throws Exception;
    }

    private static Reading read(String source, Call call) {
        try {
            BigDecimal value = call.get();
            if (value == null || value.signum() <= 0) {
                return new Reading(source, null, "Respuesta sin un precio válido");
            }
            return new Reading(source, value, null);
        } catch (Exception e) {
            String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            return new Reading(source, null, message.length() > 200 ? message.substring(0, 200) : message);
        }
    }
}
