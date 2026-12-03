package co.posgomez.server.gold;

import co.posgomez.application.gold.MarketPrices;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The adapters against a local server that answers like the real services (responses seen in December 2026). */
class MarketSourcesTest {

    HttpServer server;
    String url;
    final Map<String, String> answers = new ConcurrentHashMap<>();
    final Map<String, String> headers = new ConcurrentHashMap<>();

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            headers.put("x-access-token", String.valueOf(exchange.getRequestHeaders().getFirst("x-access-token")));
            headers.put("query", String.valueOf(exchange.getRequestURI().getRawQuery()));
            String body = answers.get(exchange.getRequestURI().getPath());
            byte[] bytes = (body == null ? "{\"error\":\"no\"}" : body).getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(body == null ? 403 : 200, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        server.start();
        url = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void goldApiCom() throws Exception {
        answers.put("/price/XAU", "{\"currency\":\"USD\",\"name\":\"Gold\",\"price\":3650.629883,\"symbol\":\"XAU\","
                + "\"updatedAt\":\"2026-12-03T01:44:46Z\"}");
        assertThat(new MarketSources.GoldApiCom(url).usdPerOunce()).isEqualByComparingTo("3650.629883");

        answers.put("/price/XAU", "{\"currency\":\"EUR\",\"price\":3100}");
        assertThatThrownBy(() -> new MarketSources.GoldApiCom(url).usdPerOunce()).hasMessageContaining("EUR");
    }

    @Test
    void goldApiIoSendsTheKey() throws Exception {
        answers.put("/api/XAU/USD", "{\"metal\":\"XAU\",\"currency\":\"USD\",\"price\":3651.2}");
        MarketSources.GoldApiIo source = new MarketSources.GoldApiIo(url, "clave-de-prueba");
        assertThat(source.usdPerOunce()).isEqualByComparingTo("3651.2");
        assertThat(headers.get("x-access-token")).isEqualTo("clave-de-prueba");

        answers.remove("/api/XAU/USD");
        assertThatThrownBy(source::usdPerOunce).isNotNull();
    }

    @Test
    void trmTakesTheLatestAlreadyInForce() throws Exception {
        answers.put("/resource/32sa-8pi3.json", """
                [{"valor":"3468.37","unidad":"COP","vigenciadesde":"2026-12-03T00:00:00.000","vigenciahasta":"2026-12-03T00:00:00.000"},
                 {"valor":"3471.10","unidad":"COP","vigenciadesde":"2026-12-02T00:00:00.000","vigenciahasta":"2026-12-02T00:00:00.000"}]""");
        // 2026-12-03 02:00 UTC is still December 2 in Colombia: the TRM of the 3rd is not in force yet.
        Clock clock = Clock.fixed(Instant.parse("2026-12-03T02:00:00Z"), ZoneOffset.UTC);
        MarketPrices.Trm trm = new MarketSources.DatosGovTrm(url, clock).trm();
        assertThat(trm.value()).isEqualByComparingTo("3471.10");
        assertThat(trm.validOn()).isEqualTo(LocalDate.of(2026, 12, 2));
        assertThat(headers.get("query")).contains("vigenciadesde").contains("limit=5");

        Clock later = Clock.fixed(Instant.parse("2026-12-03T15:00:00Z"), ZoneOffset.UTC);
        assertThat(new MarketSources.DatosGovTrm(url, later).trm().value()).isEqualByComparingTo("3468.37");

        Clock early = Clock.fixed(Instant.parse("2026-11-01T15:00:00Z"), ZoneOffset.UTC);
        assertThatThrownBy(() -> new MarketSources.DatosGovTrm(url, early).trm()).hasMessageContaining("No hay TRM");
    }
}
