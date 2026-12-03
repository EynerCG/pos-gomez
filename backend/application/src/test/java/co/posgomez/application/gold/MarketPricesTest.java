package co.posgomez.application.gold;

import co.posgomez.application.Fakes;
import co.posgomez.application.security.AuditLog;
import co.posgomez.domain.common.Ids;
import co.posgomez.domain.security.PermissionDeniedException;
import co.posgomez.domain.security.Role;
import co.posgomez.domain.security.Scope;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MarketPricesTest {

    final Fakes.TestClock clock = new Fakes.TestClock();
    final Fakes.Quotes quotes = new Fakes.Quotes();
    final AuditLog audit = new AuditLog(new Fakes.Audit(), clock);
    final SettingsService settings = new SettingsService(new Fakes.SettingsStore(), audit, clock);
    final RateService rates = new RateService(new Fakes.Karats(), quotes, new Fakes.BuyRates(), settings, audit, clock);

    final Scope owner = new Scope(Ids.next(), Role.OWNER, Optional.empty());
    final Scope admin = new Scope(Ids.next(), Role.ADMIN, Optional.of(Ids.next()));

    static MarketPrices.GoldSource gold(String name, String price) {
        return new MarketPrices.GoldSource() {
            public String name() {
                return name;
            }

            public BigDecimal usdPerOunce() throws IOException {
                if (price == null) {
                    throw new IOException("Sin conexión");
                }
                return new BigDecimal(price);
            }
        };
    }

    static MarketPrices.TrmSource trm(String value) {
        return new MarketPrices.TrmSource() {
            public String name() {
                return "TRM de prueba";
            }

            public MarketPrices.Trm trm() throws IOException {
                if (value == null) {
                    throw new IOException("Sin conexión");
                }
                return new MarketPrices.Trm(new BigDecimal(value), LocalDate.of(2026, 12, 2));
            }
        };
    }

    MarketPrices market(MarketPrices.TrmSource trm, MarketPrices.GoldSource... gold) {
        return new MarketPrices(List.of(gold), trm, rates, clock);
    }

    @Test
    void registersTheMedianOfTheSourcesAsASystemQuote() {
        MarketPrices market = market(trm("4000"), gold("A", "3000"), gold("B", "3010"), gold("C", "3020"));
        MarketPrices.Check r = market.refresh(owner);

        assertThat(r.registered()).isTrue();
        assertThat(r.problem()).isNull();
        assertThat(r.usdPerOunce()).isEqualByComparingTo("3010");
        assertThat(r.quote().source()).isEqualTo("Automático: A, B, C y TRM TRM de prueba");
        assertThat(r.quote().responsibleId()).isNull();
        assertThat(rates.latestQuote()).contains(r.quote());
        assertThat(market.last(owner)).isEqualTo(r);
    }

    @Test
    void isStaleWithoutAQuoteOrWhenTheLatestIsOld() {
        MarketPrices market = market(trm("4000"), gold("A", "3000"));
        assertThat(market.stale(Duration.ofHours(1))).isTrue();

        market.refresh(owner);
        assertThat(market.stale(Duration.ofHours(1))).isFalse();

        clock.advance(Duration.ofMinutes(61));
        assertThat(market.stale(Duration.ofHours(1))).isTrue();
    }

    @Test
    void anUnavailableSourceIsSkippedAndAnEvenCountAveragesTheMiddle() {
        MarketPrices.Check r = market(trm("4000"), gold("A", "3000"), gold("B", null), gold("C", "3020"))
                .refreshAutomatically();
        assertThat(r.registered()).isTrue();
        assertThat(r.usdPerOunce()).isEqualByComparingTo("3010");
        assertThat(r.gold().get(1).error()).isEqualTo("Sin conexión");
        assertThat(r.quote().source()).isEqualTo("Automático: A, C y TRM TRM de prueba");
    }

    @Test
    void nothingIsRegisteredWhenAChecksFails() {
        assertThat(market(trm("4000"), gold("A", null)).refreshAutomatically().problem())
                .isEqualTo("Ninguna fuente del precio del oro respondió");
        assertThat(market(trm(null), gold("A", "3000")).refreshAutomatically().problem())
                .isEqualTo("No se pudo consultar la TRM");
        assertThat(market(trm("4000"), gold("A", "0")).refreshAutomatically().gold().getFirst().error())
                .isEqualTo("Respuesta sin un precio válido");
        assertThat(market(trm("4000"), gold("A", "3000"), gold("B", "3100")).refreshAutomatically().problem())
                .startsWith("Las fuentes del precio del oro no coinciden");
        assertThat(rates.latestQuote()).isEmpty();
    }

    @Test
    void aBigJumpFromTheLastMarketQuoteNeedsAPerson() {
        assertThat(market(trm("4000"), gold("A", "3000")).refreshAutomatically().registered()).isTrue();
        assertThat(market(trm("4000"), gold("A", "3400")).refreshAutomatically().registered()).isTrue();
        MarketPrices.Check jump = market(trm("4000"), gold("A", "4000")).refreshAutomatically();
        assertThat(jump.registered()).isFalse();
        assertThat(jump.problem()).contains("regístralo a mano");
    }

    @Test
    void onlyWhoSetsRatesCanAsk() {
        MarketPrices market = market(trm("4000"), gold("A", "3000"));
        assertThat(market.last(owner)).isNull();
        assertThatThrownBy(() -> market.refresh(admin)).isInstanceOf(PermissionDeniedException.class);
        assertThatThrownBy(() -> market.last(admin)).isInstanceOf(PermissionDeniedException.class);
    }
}
