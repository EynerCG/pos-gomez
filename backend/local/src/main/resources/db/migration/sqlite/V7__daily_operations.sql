-- Day-to-day operations on the station (same changes as the cloud).
ALTER TABLE purchase_lines ADD COLUMN gold_type VARCHAR(10) NOT NULL DEFAULT 'LOOSE';
ALTER TABLE purchase_lines ADD COLUMN pieces INTEGER;

ALTER TABLE settings ADD COLUMN receipt_format VARCHAR(12) NOT NULL DEFAULT 'TICKET_80MM';
ALTER TABLE settings ADD COLUMN weight_decimals INTEGER NOT NULL DEFAULT 3;

ALTER TABLE smelting_lots ADD COLUMN cancel_reason VARCHAR(300);
ALTER TABLE smelting_lots ADD COLUMN cancelled_at_ms BIGINT;
ALTER TABLE smelting_lots ADD COLUMN cancelled_by VARCHAR(36);
