package co.posgomez.application.gold;

import co.posgomez.application.Fakes;
import co.posgomez.application.NotFoundException;
import co.posgomez.application.security.AuditLog;
import co.posgomez.application.sync.StationRates;
import co.posgomez.domain.common.BusinessRuleException;
import co.posgomez.domain.common.Grams;
import co.posgomez.domain.common.Ids;
import co.posgomez.domain.common.Money;
import co.posgomez.domain.gold.BuyRate;
import co.posgomez.domain.gold.Karat;
import co.posgomez.domain.gold.ReferenceQuote;
import co.posgomez.domain.gold.Rounding;
import co.posgomez.domain.gold.Settings;
import co.posgomez.domain.security.AuditEntry;
import co.posgomez.domain.security.PermissionDeniedException;
import co.posgomez.domain.security.Role;
import co.posgomez.domain.security.Scope;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RateServiceTest {

    final Fakes.TestClock clock = new Fakes.TestClock();
    final Fakes.Karats karats = new Fakes.Karats();
    final Fakes.Quotes quotes = new Fakes.Quotes();
    final Fakes.BuyRates rates = new Fakes.BuyRates();
    final Fakes.SettingsStore settingsStore = new Fakes.SettingsStore();
    final Fakes.Audit auditStore = new Fakes.Audit();
    final AuditLog audit = new AuditLog(auditStore, clock);
    final SettingsService settings = new SettingsService(settingsStore, audit, clock);
    final RateService service = new RateService(karats, quotes, rates, settings, audit, clock);

    final Scope owner = new Scope(Ids.next(), Role.OWNER, Optional.empty());
    final Scope admin = new Scope(Ids.next(), Role.ADMIN, Optional.of(Ids.next()));
    Karat k24;
    Karat k18;

    @BeforeEach
    void karats() {
        k24 = service.createKarat(owner, "24k", "Oro 24 kilates", 999, 1);
        k18 = service.createKarat(owner, "18K", "Oro 18 kilates", 750, 4);
    }

    @Test
    void onlyTheOwnerManagesKaratsAndPrices() {
        assertThat(k24.code()).isEqualTo("24K");
        assertThatThrownBy(() -> service.createKarat(owner, "18K", "Repetida", 750, 9)).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> service.createKarat(admin, "14K", "X", 585, 5)).isInstanceOf(PermissionDeniedException.class);
        assertThatThrownBy(() -> service.registerDirectQuote(admin, Money.cop("400000"), null))
                .isInstanceOf(PermissionDeniedException.class);
        assertThatThrownBy(() -> service.setManual(admin, k18.id(), Money.cop("250000"), null))
                .isInstanceOf(PermissionDeniedException.class);
        assertThatThrownBy(() -> settings.update(admin, settings.get())).isInstanceOf(PermissionDeniedException.class);
    }

    @Test
    void previewDoesNotSaveAndApplyDoes() {
        ReferenceQuote q = service.registerMarketQuote(owner, new BigDecimal("3615.5"), new BigDecimal("3437.49"), "Mercado");
        assertThat(service.latestQuote()).contains(q);

        List<BuyRate> preview = service.preview(owner, q.id(), BigDecimal.ZERO);
        assertThat(preview).hasSize(2);
        assertThat(service.current()).allMatch(RateService.CurrentRate::expired);

        service.applyAutoCalculation(owner, q.id(), null);
        assertThat(service.current()).noneMatch(RateService.CurrentRate::expired);
        // Default 12 % margin and rounding down to $100: 18K = 263,721.06 → 263,700.
        BuyRate r18 = service.history(k18.id(), 5).getFirst();
        assertThat(r18.pricePerGram().exact()).isEqualTo(Money.cop("263721.06"));
        assertThat(r18.price()).isEqualTo(Money.cop("263700"));
        assertThat(auditStore.data).extracting(AuditEntry::action).contains("REGISTER_QUOTE", "SET_RATE");

        assertThatThrownBy(() -> service.preview(owner, q.id(), new BigDecimal("100"))).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> service.preview(owner, Ids.next(), null)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void rateExpiresOverTimeAndInactiveKaratIsNotListed() {
        service.setManual(owner, k18.id(), Money.cop("263720.82"), "Pizarra");
        assertThat(service.quote(k18.id(), Grams.of("1")).rateExpired()).isFalse();

        clock.advance(Duration.ofHours(25));
        assertThat(service.quote(k18.id(), Grams.of("1")).rateExpired()).isTrue();
        assertThatThrownBy(() -> service.quote(k24.id(), Grams.of("1"))).isInstanceOf(BusinessRuleException.class);

        service.updateKarat(owner, k24.id(), "Oro 24", 999, false, 1);
        assertThat(service.current()).extracting(c -> c.karat().code()).containsExactly("18K");
        assertThatThrownBy(() -> service.history(Ids.next(), 5)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void defaultSettingsAndChanges() {
        assertThat(settings.get().buyMargin()).isEqualByComparingTo("12");
        Settings base = settings.get();
        Settings next = new Settings(Rounding.NONE, new Rounding(Rounding.Mode.UP, Money.cop("1000")), new BigDecimal("10"),
                Duration.ofHours(8), base.maxAdjustment(), base.smeltingLossTolerance(), base.company(), null, 2,
                null, true, clock.instant());
        settings.update(owner, next);

        service.setManual(owner, k18.id(), Money.cop("263720.82"), null);
        RateService.Quote q = service.quote(k18.id(), Grams.of("4.37"));
        assertThat(q.rate().price()).isEqualTo(Money.cop("263720.82"));
        assertThat(q.total().rounded()).isEqualTo(Money.cop("1153000"));
        assertThat(auditStore.data.getLast().action()).isEqualTo("SET_RATE");
    }

    @Test
    void stationReceivesRatesWithoutDuplicates() {
        BuyRate rate = service.setManual(owner, k18.id(), Money.cop("250000"), null);
        Fakes.BuyRates stationRates = new Fakes.BuyRates();
        Fakes.SettingsStore stationSettings = new Fakes.SettingsStore();
        StationRates.Apply apply = new StationRates.Apply(new Fakes.Karats(), stationRates,
                new SettingsService(stationSettings, audit, clock));
        StationRates received = new StationRates(service.karats(), List.of(rate), settings.get());
        apply.apply(received);
        apply.apply(received);
        assertThat(stationRates.history(k18.id(), co.posgomez.application.Page.first(10))).hasSize(1);
        assertThat(stationSettings.get()).isPresent();
    }
}
