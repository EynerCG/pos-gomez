-- Traditional Colombian gold weights (castellano, tomín, real) and the unit each purchase line was weighed in.
-- Defaults: values published by Banco de la República. Weights are still stored in milligrams.
ALTER TABLE settings ADD COLUMN castellano_mg INTEGER NOT NULL DEFAULT 4600;
ALTER TABLE settings ADD COLUMN tomin_mg INTEGER NOT NULL DEFAULT 575;
ALTER TABLE settings ADD COLUMN real_mg INTEGER NOT NULL DEFAULT 287;
ALTER TABLE purchase_lines ADD COLUMN weight_unit VARCHAR(12) NOT NULL DEFAULT 'GRAM';
ALTER TABLE purchase_lines ADD COLUMN unit_mg INTEGER NOT NULL DEFAULT 1000;
