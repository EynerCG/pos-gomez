-- Only on the station: its identity in the cloud and the outbox (ADR-003).

-- A single row (id = 'STATION'), written when the organization is downloaded from the cloud.
CREATE TABLE station_identity (
    id         VARCHAR(10) PRIMARY KEY,
    station_id VARCHAR(36) NOT NULL,
    branch_id  VARCHAR(36) NOT NULL,
    prefix     VARCHAR(6)  NOT NULL
);

-- What changed on the station and has not been confirmed by the cloud yet.
-- It is written in the same transaction as the change itself.
CREATE TABLE outbox (
    id            VARCHAR(36)  PRIMARY KEY,
    entity        VARCHAR(20)  NOT NULL,
    entity_id     VARCHAR(36)  NOT NULL,
    created_at_ms BIGINT       NOT NULL,
    sent_at_ms    BIGINT,
    attempts      INTEGER      NOT NULL DEFAULT 0,
    last_error    VARCHAR(500)
);
CREATE INDEX idx_outbox_pending ON outbox (sent_at_ms, created_at_ms);
