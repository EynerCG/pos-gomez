-- Milestone 10: change feed of the cloud. Every fact stored gets an increasing sequence number; each station
-- downloads the changes of its branch after the last number it saw (ADR-003). Only in the cloud.
CREATE TABLE change_feed (
    seq               BIGSERIAL   PRIMARY KEY,
    entity            VARCHAR(20) NOT NULL,
    entity_id         VARCHAR(36) NOT NULL,
    branch_id         VARCHAR(36),
    origin_station_id VARCHAR(36),
    recorded_at_ms    BIGINT      NOT NULL
);
CREATE INDEX idx_change_feed_branch ON change_feed (branch_id, seq);
