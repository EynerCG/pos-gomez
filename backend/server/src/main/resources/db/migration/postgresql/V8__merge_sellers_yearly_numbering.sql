-- Merging duplicate sellers and optional yearly numbering of purchase receipts.
ALTER TABLE sellers ADD COLUMN merged_into VARCHAR(36);
CREATE INDEX idx_purchases_seller ON purchases (seller_id);
ALTER TABLE settings ADD COLUMN yearly_numbering BOOLEAN NOT NULL DEFAULT FALSE;
