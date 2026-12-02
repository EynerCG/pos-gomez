-- Milestone 2: gold karats, reference quote, buy rates and settings.
-- Portable types (ADR-004): money in cents, timestamps in UTC milliseconds.
-- Percentages in hundredths (12.5 % = 1250). USD per ounce and TRM in thousandths (3,615.5 = 3615500).

CREATE TABLE karats (
    id                 VARCHAR(36) PRIMARY KEY,
    code               VARCHAR(10) NOT NULL UNIQUE,
    name               VARCHAR(60) NOT NULL,
    purity_thousandths INTEGER     NOT NULL CHECK (purity_thousandths BETWEEN 1 AND 1000),
    active             BOOLEAN     NOT NULL DEFAULT TRUE,
    sort_order         INTEGER     NOT NULL DEFAULT 0
);

CREATE TABLE reference_quotes (
    id                  VARCHAR(36)  PRIMARY KEY,
    fine_gram_cents     BIGINT       NOT NULL CHECK (fine_gram_cents > 0),
    usd_per_ounce_milli BIGINT,
    trm_milli           BIGINT,
    source              VARCHAR(120) NOT NULL,
    quoted_at_ms        BIGINT       NOT NULL,
    responsible_id      VARCHAR(36)
);
CREATE INDEX idx_reference_quotes_date ON reference_quotes (quoted_at_ms DESC);

-- Never updated: every price change is a new row (history).
CREATE TABLE buy_rates (
    id                VARCHAR(36)  PRIMARY KEY,
    karat_id          VARCHAR(36)  NOT NULL REFERENCES karats (id),
    exact_cents       BIGINT       NOT NULL,
    price_cents       BIGINT       NOT NULL CHECK (price_cents > 0),
    effective_from_ms BIGINT       NOT NULL,
    source            VARCHAR(120) NOT NULL,
    responsible_id    VARCHAR(36),
    quote_id          VARCHAR(36),
    margin_hundredths INTEGER
);
CREATE INDEX idx_buy_rates_karat ON buy_rates (karat_id, effective_from_ms DESC);

-- A single row (id = 'COMPANY'). When it does not exist the application uses the defaults.
CREATE TABLE settings (
    id                        VARCHAR(10)  PRIMARY KEY,
    rate_rounding_mode        VARCHAR(10)  NOT NULL,
    rate_rounding_cents       BIGINT       NOT NULL,
    total_rounding_mode       VARCHAR(10)  NOT NULL,
    total_rounding_cents      BIGINT       NOT NULL,
    buy_margin_hundredths     INTEGER      NOT NULL,
    max_rate_age_minutes      INTEGER      NOT NULL,
    max_adjustment_hundredths INTEGER      NOT NULL,
    loss_tolerance_hundredths INTEGER      NOT NULL,
    company_name              VARCHAR(120) NOT NULL DEFAULT '',
    company_tax_id            VARCHAR(20)  NOT NULL DEFAULT '',
    company_address           VARCHAR(200) NOT NULL DEFAULT '',
    company_phone             VARCHAR(30)  NOT NULL DEFAULT '',
    updated_at_ms             BIGINT       NOT NULL
);

-- Initial karats (purity can be adjusted later). Fixed IDs so cloud and station match.
INSERT INTO karats (id, code, name, purity_thousandths, active, sort_order) VALUES ('00000000-0000-7000-8000-000000000001', '24K', 'Oro 24 kilates', 999, TRUE, 1);
INSERT INTO karats (id, code, name, purity_thousandths, active, sort_order) VALUES ('00000000-0000-7000-8000-000000000002', '22K', 'Oro 22 kilates', 916, TRUE, 2);
INSERT INTO karats (id, code, name, purity_thousandths, active, sort_order) VALUES ('00000000-0000-7000-8000-000000000003', '21K', 'Oro 21 kilates', 875, TRUE, 3);
INSERT INTO karats (id, code, name, purity_thousandths, active, sort_order) VALUES ('00000000-0000-7000-8000-000000000004', '18K', 'Oro 18 kilates', 750, TRUE, 4);
INSERT INTO karats (id, code, name, purity_thousandths, active, sort_order) VALUES ('00000000-0000-7000-8000-000000000005', '14K', 'Oro 14 kilates', 585, TRUE, 5);
INSERT INTO karats (id, code, name, purity_thousandths, active, sort_order) VALUES ('00000000-0000-7000-8000-000000000006', '10K', 'Oro 10 kilates', 417, TRUE, 6);
INSERT INTO karats (id, code, name, purity_thousandths, active, sort_order) VALUES ('00000000-0000-7000-8000-000000000007', '9K', 'Oro 9 kilates', 375, TRUE, 7);
