-- Where the price of each purchase line came from: base, quote and margin, frozen when buying,
-- and who changed it by hand and why. Null in lines bought before.
ALTER TABLE purchase_lines ADD COLUMN rate_id VARCHAR(36);
ALTER TABLE purchase_lines ADD COLUMN rate_source VARCHAR(60);
ALTER TABLE purchase_lines ADD COLUMN quote_id VARCHAR(36);
ALTER TABLE purchase_lines ADD COLUMN quote_fine_cents BIGINT;
ALTER TABLE purchase_lines ADD COLUMN quote_trm_milli BIGINT;
ALTER TABLE purchase_lines ADD COLUMN rate_margin_hundredths INTEGER;
ALTER TABLE purchase_lines ADD COLUMN price_reason VARCHAR(200);
ALTER TABLE purchase_lines ADD COLUMN price_adjusted_by VARCHAR(36);
