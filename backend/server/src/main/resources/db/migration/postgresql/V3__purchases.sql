-- Milestone 4 and 6: sellers, purchases, cash shifts, cash movements and the gold ledger.
-- Portable types (ADR-004): money in cents, weight in milligrams, timestamps in UTC milliseconds.
-- Phase 1 pays in cash only (decision of 2026-12-02).

-- Basic seller (milestone 4). Not unique by document: two offline stations may register the same person;
-- duplicates are merged in milestone 3 (KYC).
CREATE TABLE sellers (
    id              VARCHAR(36)  PRIMARY KEY,
    document_type   VARCHAR(10)  NOT NULL,
    document_number VARCHAR(20)  NOT NULL,
    name            VARCHAR(120) NOT NULL,
    phone           VARCHAR(30)  NOT NULL DEFAULT '',
    data_consent    BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at_ms   BIGINT       NOT NULL
);
CREATE INDEX idx_sellers_document ON sellers (document_type, document_number);

CREATE TABLE shifts (
    id               VARCHAR(36) PRIMARY KEY,
    branch_id        VARCHAR(36) NOT NULL REFERENCES branches (id),
    station_id       VARCHAR(36),
    opening_cents    BIGINT      NOT NULL CHECK (opening_cents >= 0),
    opened_by        VARCHAR(36),
    opened_at_ms     BIGINT      NOT NULL,
    status           VARCHAR(10) NOT NULL CHECK (status IN ('OPEN', 'CLOSED')),
    expected_cents   BIGINT,
    counted_cents    BIGINT,
    difference_cents BIGINT,
    closed_by        VARCHAR(36),
    closed_at_ms     BIGINT
);
CREATE INDEX idx_shifts_open ON shifts (branch_id, station_id, status);

CREATE TABLE purchases (
    id              VARCHAR(36)  PRIMARY KEY,
    idempotency_key VARCHAR(36)  NOT NULL UNIQUE,
    number          VARCHAR(20)  NOT NULL UNIQUE,
    branch_id       VARCHAR(36)  NOT NULL REFERENCES branches (id),
    station_id      VARCHAR(36),
    shift_id        VARCHAR(36)  NOT NULL REFERENCES shifts (id),
    seller_id       VARCHAR(36)  NOT NULL REFERENCES sellers (id),
    exact_cents     BIGINT       NOT NULL,
    paid_cents      BIGINT       NOT NULL CHECK (paid_cents >= 0),
    rate_expired    BOOLEAN      NOT NULL DEFAULT FALSE,
    status          VARCHAR(12)  NOT NULL CHECK (status IN ('CONFIRMED', 'VOIDED')),
    created_by      VARCHAR(36),
    created_at_ms   BIGINT       NOT NULL,
    void_reason     VARCHAR(300),
    voided_by       VARCHAR(36),
    voided_at_ms    BIGINT
);
CREATE INDEX idx_purchases_branch_date ON purchases (branch_id, created_at_ms DESC);

-- Lines never change after the purchase.
CREATE TABLE purchase_lines (
    id                 VARCHAR(36)  PRIMARY KEY,
    purchase_id        VARCHAR(36)  NOT NULL REFERENCES purchases (id),
    position           INTEGER      NOT NULL,
    description        VARCHAR(120) NOT NULL,
    karat_id           VARCHAR(36)  NOT NULL REFERENCES karats (id),
    karat_code         VARCHAR(10)  NOT NULL,
    purity_thousandths INTEGER      NOT NULL,
    gross_mg           BIGINT       NOT NULL CHECK (gross_mg > 0),
    deduction_mg       BIGINT       NOT NULL DEFAULT 0,
    rate_price_cents   BIGINT       NOT NULL,
    price_cents        BIGINT       NOT NULL CHECK (price_cents > 0)
);
CREATE INDEX idx_purchase_lines_purchase ON purchase_lines (purchase_id, position);

-- Insert only.
CREATE TABLE cash_movements (
    id            VARCHAR(36)  PRIMARY KEY,
    shift_id      VARCHAR(36)  NOT NULL REFERENCES shifts (id),
    branch_id     VARCHAR(36)  NOT NULL,
    type          VARCHAR(30)  NOT NULL,
    amount_cents  BIGINT       NOT NULL CHECK (amount_cents > 0),
    reference     VARCHAR(36),
    note          VARCHAR(200) NOT NULL DEFAULT '',
    created_by    VARCHAR(36),
    created_at_ms BIGINT       NOT NULL
);
CREATE INDEX idx_cash_movements_shift ON cash_movements (shift_id);

-- Gold ledger (kardex de gramos). Insert only: mistakes are corrected with an opposite movement.
CREATE TABLE ledger_movements (
    id                 VARCHAR(36) PRIMARY KEY,
    branch_id          VARCHAR(36) NOT NULL,
    karat_id           VARCHAR(36) NOT NULL,
    purity_thousandths INTEGER     NOT NULL,
    gross_mg           BIGINT      NOT NULL CHECK (gross_mg > 0),
    fine_mg            BIGINT      NOT NULL CHECK (fine_mg > 0),
    direction          VARCHAR(3)  NOT NULL CHECK (direction IN ('IN', 'OUT')),
    type               VARCHAR(20) NOT NULL,
    document_id        VARCHAR(36) NOT NULL,
    occurred_at_ms     BIGINT      NOT NULL
);
CREATE INDEX idx_ledger_branch_karat ON ledger_movements (branch_id, karat_id);

-- Last receipt number used per prefix (each station has its own prefix; the web uses WEB).
CREATE TABLE receipt_sequences (
    prefix     VARCHAR(10) PRIMARY KEY,
    last_value BIGINT      NOT NULL
);
