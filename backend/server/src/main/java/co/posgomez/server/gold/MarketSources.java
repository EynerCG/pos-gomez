package co.posgomez.server.gold;

import co.posgomez.application.gold.MarketPrices;
import co.posgomez.application.gold.RateService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Public market sources used by {@link MarketPrices}. Only in the cloud: stations receive the quote on sync.
 * <ul>
 *   <li><b>gold-api.com</b>: spot gold in USD per ounce, free and without a key.</li>
 *   <li><b>GoldAPI.io</b>: only if POS_GOLDAPI_KEY is set (free plan of about 100 calls a month). With two
 *       sources the price is cross-checked.</li>
 *   <li><b>datos.gov.co</b>: official TRM published by the Superintendencia Financiera.</li>
 * </ul>
 */
@Configuration
@EnableScheduling
class MarketSources {

    private static final Logger log = LoggerFactory.getLogger(MarketSources.class);
    private static final JsonMapper JSON = JsonMapper.builder().build();

    static RestClient client(String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(10));
        return RestClient.builder().baseUrl(baseUrl).requestFactory(factory)
                .defaultHeader("User-Agent", "pos-gomez/0.1").build();
    }

    static JsonNode json(String body) {
        return JSON.readTree(body);
    }

    /** gold-api.com: {"price": 3650.62, "symbol": "XAU", "currency": "USD", ...}. */
    static final class GoldApiCom implements MarketPrices.GoldSource {
        private final RestClient client;

        GoldApiCom(String baseUrl) {
            this.client = client(baseUrl);
        }

        public String name() {
            return "gold-api.com";
        }

        public BigDecimal usdPerOunce() {
            JsonNode n = json(client.get().uri("/price/XAU").retrieve().body(String.class));
            if (!"USD".equals(n.path("currency").asString(""))) {
                throw new IllegalStateException("Moneda inesperada: " + n.path("currency").asString(""));
            }
            return n.path("price").decimalValue();
        }
    }

    /** GoldAPI.io with an access key: {"price": 3650.6, "currency": "USD", "metal": "XAU", ...}. */
    static final class GoldApiIo implements MarketPrices.GoldSource {
        private final RestClient client;
        private final String key;

        GoldApiIo(String baseUrl, String key) {
            this.client = client(baseUrl);
            this.key = key;
        }

        public String name() {
            return "GoldAPI.io";
        }

        public BigDecimal usdPerOunce() {
            JsonNode n = json(client.get().uri("/api/XAU/USD").header("x-access-token", key).retrieve()
                    .body(String.class));
            return n.path("price").decimalValue();
        }
    }

    /**
     * Dataset 32sa-8pi3 of datos.gov.co: [{"valor": "3468.37", "vigenciadesde": "2026-12-03T00:00:00.000"}, ...].
     * Takes the latest TRM already in force in Colombia.
     */
    static final class DatosGovTrm implements MarketPrices.TrmSource {
        private final RestClient client;
        private final Clock clock;

        DatosGovTrm(String baseUrl, Clock clock) {
            this.client = client(baseUrl);
            this.clock = clock;
        }

        public String name() {
            return "datos.gov.co";
        }

        public MarketPrices.Trm trm() {
            JsonNode rows = json(client.get()
                    .uri("/resource/32sa-8pi3.json?$order=vigenciadesde DESC&$limit=5").retrieve().body(String.class));
            LocalDate today = LocalDate.now(clock.withZone(co.posgomez.application.dashboard.DashboardService.COLOMBIA));
            for (JsonNode row : rows) {
                LocalDate from = LocalDateTime.parse(row.path("vigenciadesde").asString()).toLocalDate();
                if (!from.isAfter(today)) {
                    return new MarketPrices.Trm(new BigDecimal(row.path("valor").asString()), from);
                }
            }
            throw new IllegalStateException("No hay TRM vigente para " + today);
        }
    }

    @Bean
    MarketPrices marketPrices(RateService rates, Clock clock,
                              @Value("${pos.market.gold-api-url:https://api.gold-api.com}") String goldApiUrl,
                              @Value("${pos.market.goldapi-io-url:https://www.goldapi.io}") String goldApiIoUrl,
                              @Value("${pos.market.goldapi-io-key:}") String goldApiIoKey,
                              @Value("${pos.market.trm-url:https://www.datos.gov.co}") String trmUrl) {
        List<MarketPrices.GoldSource> gold = new ArrayList<>();
        gold.add(new GoldApiCom(goldApiUrl));
        if (!goldApiIoKey.isBlank()) {
            gold.add(new GoldApiIo(goldApiIoUrl, goldApiIoKey));
        }
        return new MarketPrices(gold, new DatosGovTrm(trmUrl, clock), rates, clock);
    }

    /** Asks the market on a schedule (by default every hour from 8 to 18, Monday to Saturday, Colombian time). */
    @Component
    @ConditionalOnProperty(name = "pos.market.enabled", havingValue = "true")
    static class Scheduler {

        private final MarketPrices market;

        Scheduler(MarketPrices market) {
            this.market = market;
        }

        /** On start (also when Render wakes the server up), asks the market if the latest quote is over an hour old. */
        @EventListener(ApplicationReadyEvent.class)
        void refreshIfStaleOnStart() {
            Thread.ofVirtual().name("market-on-start").start(() -> {
                try {
                    if (market.stale(Duration.ofHours(1))) {
                        refresh();
                    }
                } catch (RuntimeException e) {
                    log.warn("No se pudo consultar el mercado al arrancar: {}", e.getMessage());
                }
            });
        }

        @Scheduled(cron = "${pos.market.cron:0 0 8-18 * * MON-SAT}", zone = "America/Bogota")
        void refresh() {
            MarketPrices.Check r = market.refreshAutomatically();
            if (r.registered()) {
                log.info("Referencia del mercado registrada: USD/oz {} y TRM {}", r.usdPerOunce(), r.trm().value());
            } else {
                log.warn("No se registró la referencia del mercado: {}", r.problem());
            }
        }
    }
}
