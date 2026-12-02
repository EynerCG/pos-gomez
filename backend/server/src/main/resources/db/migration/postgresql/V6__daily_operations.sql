-- Day-to-day operations: gold type and pieces per line, receipt settings and cancelling a lot.
ALTER TABLE purchase_lines ADD COLUMN gold_type VARCHAR(10) NOT NULL DEFAULT 'LOOSE';
ALTER TABLE purchase_lines ADD COLUMN pieces INTEGER;

ALTER TABLE settings ADD COLUMN receipt_format VARCHAR(12) NOT NULL DEFAULT 'TICKET_80MM';
ALTER TABLE settings ADD COLUMN weight_decimals INTEGER NOT NULL DEFAULT 3;

ALTER TABLE smelting_lots ADD COLUMN cancel_reason VARCHAR(300);
ALTER TABLE smelting_lots ADD COLUMN cancelled_at_ms BIGINT;
ALTER TABLE smelting_lots ADD COLUMN cancelled_by VARCHAR(36);
ALTER TABLE smelting_lots DROP CONSTRAINT smelting_lots_status_check;
ALTER TABLE smelting_lots ADD CONSTRAINT smelting_lots_status_check
    CHECK (status IN ('IN_CRUCIBLE', 'SMELTED', 'ASSAYED', 'SOLD', 'CANCELLED'));
