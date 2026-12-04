-- Grano: 1/12 tomín (castellano = 96 granos), 48 mg by default.
ALTER TABLE settings ADD COLUMN grain_mg INTEGER NOT NULL DEFAULT 48;
