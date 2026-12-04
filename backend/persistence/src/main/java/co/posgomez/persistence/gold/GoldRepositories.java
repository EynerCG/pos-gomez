package co.posgomez.persistence.gold;

import co.posgomez.application.Page;
import co.posgomez.application.gold.GoldPorts;
import co.posgomez.domain.common.Money;
import co.posgomez.domain.common.Purity;
import co.posgomez.domain.gold.BuyRate;
import co.posgomez.domain.gold.Karat;
import co.posgomez.domain.gold.Price;
import co.posgomez.domain.gold.ReferenceQuote;
import co.posgomez.domain.gold.Rounding;
import co.posgomez.domain.gold.Settings;
import co.posgomez.domain.gold.WeightEquivalences;
import co.posgomez.domain.common.Grams;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.PageRequest;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static co.posgomez.persistence.Columns.fromHundredths;
import static co.posgomez.persistence.Columns.fromThousandths;
import static co.posgomez.persistence.Columns.hundredths;
import static co.posgomez.persistence.Columns.text;
import static co.posgomez.persistence.Columns.thousandths;
import static co.posgomez.persistence.Columns.uuid;

/** JPA adapters for gold rates and settings (cloud and station). */
@Configuration
public class GoldRepositories {

    static final String SETTINGS_ID = "COMPANY";

    @Bean
    GoldPorts.KaratRepository karatRepository(KaratJpa jpa) {
        return new GoldPorts.KaratRepository() {
            public void save(Karat k) {
                KaratEntity e = jpa.findById(k.id().toString()).orElseGet(KaratEntity::new);
                e.id = k.id().toString();
                e.code = k.code();
                e.name = k.name();
                e.purityThousandths = k.purity().thousandths();
                e.active = k.active();
                e.sortOrder = k.sortOrder();
                jpa.save(e);
            }

            public Optional<Karat> byId(UUID id) {
                return jpa.findById(id.toString()).map(GoldRepositories::karat);
            }

            public Optional<Karat> byCode(String code) {
                return jpa.findByCode(code).map(GoldRepositories::karat);
            }

            public List<Karat> all() {
                return jpa.findAllByOrderBySortOrderAscCodeAsc().stream().map(GoldRepositories::karat).toList();
            }
        };
    }

    @Bean
    GoldPorts.QuoteRepository quoteRepository(QuoteJpa jpa) {
        return new GoldPorts.QuoteRepository() {
            public void save(ReferenceQuote q) {
                QuoteEntity e = new QuoteEntity();
                e.id = q.id().toString();
                e.fineGramCents = q.fineGramPrice().cents();
                e.usdPerOunceMilli = q.usdPerOunce() == null ? null : thousandths(q.usdPerOunce());
                e.trmMilli = q.trm() == null ? null : thousandths(q.trm());
                e.source = q.source();
                e.quotedAtMs = q.quotedAt().toEpochMilli();
                e.responsibleId = text(q.responsibleId());
                jpa.save(e);
            }

            public Optional<ReferenceQuote> byId(UUID id) {
                return jpa.findById(id.toString()).map(GoldRepositories::quote);
            }

            public Optional<ReferenceQuote> latest() {
                return jpa.findFirstByOrderByQuotedAtMsDesc().map(GoldRepositories::quote);
            }

            public java.util.List<ReferenceQuote> between(java.time.Instant from, java.time.Instant to) {
                return jpa.findByQuotedAtMsGreaterThanEqualAndQuotedAtMsLessThanOrderByQuotedAtMsAsc(from.toEpochMilli(),
                        to.toEpochMilli()).stream().map(GoldRepositories::quote).toList();
            }
        };
    }

    @Bean
    GoldPorts.BuyRateRepository buyRateRepository(BuyRateJpa jpa) {
        return new GoldPorts.BuyRateRepository() {
            public void save(BuyRate r) {
                BuyRateEntity e = new BuyRateEntity();
                e.id = r.id().toString();
                e.karatId = r.karatId().toString();
                e.exactCents = r.pricePerGram().exact().cents();
                e.priceCents = r.pricePerGram().rounded().cents();
                e.effectiveFromMs = r.effectiveFrom().toEpochMilli();
                e.source = r.source();
                e.responsibleId = text(r.responsibleId());
                e.quoteId = text(r.quoteId());
                e.marginHundredths = r.margin() == null ? null : hundredths(r.margin());
                jpa.save(e);
            }

            public Optional<BuyRate> current(UUID karatId) {
                return jpa.findFirstByKaratIdOrderByEffectiveFromMsDescIdDesc(karatId.toString())
                        .map(GoldRepositories::buyRate);
            }

            public List<BuyRate> history(UUID karatId, Page page) {
                return jpa.findByKaratIdOrderByEffectiveFromMsDescIdDesc(karatId.toString(),
                        PageRequest.of(page.number(), page.size()))
                        .stream().map(GoldRepositories::buyRate).toList();
            }

            public boolean exists(UUID id) {
                return jpa.existsById(id.toString());
            }
        };
    }

    @Bean
    GoldPorts.SettingsRepository settingsRepository(SettingsJpa jpa) {
        return new GoldPorts.SettingsRepository() {
            public Optional<Settings> get() {
                return jpa.findById(SETTINGS_ID).map(GoldRepositories::settings);
            }

            public void save(Settings s) {
                SettingsEntity e = jpa.findById(SETTINGS_ID).orElseGet(SettingsEntity::new);
                e.id = SETTINGS_ID;
                e.rateRoundingMode = s.rateRounding().mode().name();
                e.rateRoundingCents = s.rateRounding().multiple().cents();
                e.totalRoundingMode = s.totalRounding().mode().name();
                e.totalRoundingCents = s.totalRounding().multiple().cents();
                e.buyMarginHundredths = hundredths(s.buyMargin());
                e.maxRateAgeMinutes = Math.toIntExact(s.maxRateAge().toMinutes());
                e.maxAdjustmentHundredths = hundredths(s.maxAdjustment());
                e.lossToleranceHundredths = hundredths(s.smeltingLossTolerance());
                e.companyName = s.company().name();
                e.companyTaxId = s.company().taxId();
                e.companyAddress = s.company().address();
                e.companyPhone = s.company().phone();
                e.receiptFormat = s.receiptFormat().name();
                e.weightDecimals = s.weightDecimals();
                e.castellanoMg = Math.toIntExact(new Grams(s.weights().castellanoGrams()).milligrams());
                e.tominMg = Math.toIntExact(new Grams(s.weights().tominGrams()).milligrams());
                e.realMg = Math.toIntExact(new Grams(s.weights().realGrams()).milligrams());
                e.grainMg = Math.toIntExact(new Grams(s.weights().grainGrams()).milligrams());
                e.yearlyNumbering = s.yearlyNumbering();
                e.updatedAtMs = s.updatedAt().toEpochMilli();
                jpa.save(e);
            }
        };
    }

    static Karat karat(KaratEntity e) {
        return new Karat(UUID.fromString(e.id), e.code, e.name, new Purity(e.purityThousandths), e.active, e.sortOrder);
    }

    static ReferenceQuote quote(QuoteEntity e) {
        return new ReferenceQuote(UUID.fromString(e.id), Money.fromCents(e.fineGramCents),
                e.usdPerOunceMilli == null ? null : fromThousandths(e.usdPerOunceMilli),
                e.trmMilli == null ? null : fromThousandths(e.trmMilli), e.source, Instant.ofEpochMilli(e.quotedAtMs),
                uuid(e.responsibleId));
    }

    static BuyRate buyRate(BuyRateEntity e) {
        return new BuyRate(UUID.fromString(e.id), UUID.fromString(e.karatId),
                new Price(Money.fromCents(e.exactCents), Money.fromCents(e.priceCents)),
                Instant.ofEpochMilli(e.effectiveFromMs), e.source, uuid(e.responsibleId), uuid(e.quoteId),
                e.marginHundredths == null ? null : fromHundredths(e.marginHundredths));
    }

    static Settings settings(SettingsEntity e) {
        return new Settings(
                new Rounding(Rounding.Mode.valueOf(e.rateRoundingMode), Money.fromCents(e.rateRoundingCents)),
                new Rounding(Rounding.Mode.valueOf(e.totalRoundingMode), Money.fromCents(e.totalRoundingCents)),
                fromHundredths(e.buyMarginHundredths), Duration.ofMinutes(e.maxRateAgeMinutes),
                fromHundredths(e.maxAdjustmentHundredths), fromHundredths(e.lossToleranceHundredths),
                new Settings.CompanyInfo(e.companyName, e.companyTaxId, e.companyAddress, e.companyPhone),
                Settings.ReceiptFormat.valueOf(e.receiptFormat), e.weightDecimals,
                new WeightEquivalences(Grams.fromMilligrams(e.castellanoMg).value(), Grams.fromMilligrams(e.tominMg).value(),
                        Grams.fromMilligrams(e.realMg).value(), Grams.fromMilligrams(e.grainMg).value()),
                e.yearlyNumbering, Instant.ofEpochMilli(e.updatedAtMs));
    }
}
