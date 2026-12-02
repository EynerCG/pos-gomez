-- Milestone 10: last change of the cloud feed this station already applied (ADR-003).
ALTER TABLE station_identity ADD COLUMN change_cursor BIGINT NOT NULL DEFAULT 0;
