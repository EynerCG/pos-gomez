package co.posgomez.application.gold;

import co.posgomez.application.Page;
import co.posgomez.domain.gold.BuyRate;
import co.posgomez.domain.gold.Karat;
import co.posgomez.domain.gold.ReferenceQuote;
import co.posgomez.domain.gold.Settings;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Output ports for gold rates and settings. */
public final class GoldPorts {

    private GoldPorts() {
    }

    public interface KaratRepository {
        void save(Karat karat);

        Optional<Karat> byId(UUID id);

        Optional<Karat> byCode(String code);

        /** Ordered by {@link Karat#sortOrder()}. */
        List<Karat> all();
    }

    public interface QuoteRepository {
        void save(ReferenceQuote quote);

        Optional<ReferenceQuote> byId(UUID id);

        Optional<ReferenceQuote> latest();

        /** Quotes taken in [from, to), oldest first. */
        List<ReferenceQuote> between(Instant from, Instant to);
    }

    public interface BuyRateRepository {
        void save(BuyRate rate);

        Optional<BuyRate> current(UUID karatId);

        /** Most recent first. */
        List<BuyRate> history(UUID karatId, Page page);

        boolean exists(UUID id);
    }

    public interface SettingsRepository {
        /** Empty only before it is saved for the first time. */
        Optional<Settings> get();

        void save(Settings settings);
    }
}
