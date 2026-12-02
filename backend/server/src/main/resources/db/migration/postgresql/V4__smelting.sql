-- Milestone 7: crucible lots, loss, assay and sale to the refinery.
-- Portable types (ADR-004): money in cents, weight in milligrams, timestamps in UTC milliseconds.

-- A purchased item belongs to at most one lot; while lot_id is empty it is in the vault.
ALTER TABLE purchase_lines ADD COLUMN lot_id VARCHAR(36);
CREATE INDEX idx_purchase_lines_lot ON purchase_lines (lot_id);

CREATE TABLE smelting_lots (
    id                   VARCHAR(36)  PRIMARY KEY,
    number               VARCHAR(20)  NOT NULL UNIQUE,
    branch_id            VARCHAR(36)  NOT NULL REFERENCES branches (id),
    station_id           VARCHAR(36),
    status               VARCHAR(12)  NOT NULL CHECK (status IN ('IN_CRUCIBLE', 'SMELTED', 'ASSAYED', 'SOLD')),
    created_by           VARCHAR(36),
    created_at_ms        BIGINT       NOT NULL,
    grain_mg             BIGINT,
    smelted_at_ms        BIGINT,
    assayed_thousandths  INTEGER,
    assay_source         VARCHAR(120),
    buyer                VARCHAR(120),
    buyer_tax_id         VARCHAR(20),
    fine_settled_mg      BIGINT,
    price_per_fine_cents BIGINT,
    deductions_cents     BIGINT,
    received_cents       BIGINT,
    sold_at_ms           BIGINT,
    sold_by              VARCHAR(36),
    notes                VARCHAR(300) NOT NULL DEFAULT ''
);
CREATE INDEX idx_smelting_lots_branch ON smelting_lots (branch_id, created_at_ms DESC);

-- What went into each lot, frozen when the lot was created (weights and cost of each item).
CREATE TABLE smelting_lot_inputs (
    purchase_line_id   VARCHAR(36) PRIMARY KEY REFERENCES purchase_lines (id),
    lot_id             VARCHAR(36) NOT NULL REFERENCES smelting_lots (id),
    purchase_id        VARCHAR(36) NOT NULL,
    karat_id           VARCHAR(36) NOT NULL,
    purity_thousandths INTEGER     NOT NULL,
    net_mg             BIGINT      NOT NULL,
    fine_mg            BIGINT      NOT NULL,
    cost_cents         BIGINT      NOT NULL
);
CREATE INDEX idx_smelting_inputs_lot ON smelting_lot_inputs (lot_id);
