-- Milestone 1: branches, users, sessions, stations and audit log.
-- Portable types (ADR-004): UUID as text and timestamps as UTC milliseconds.

CREATE TABLE branches (
    id      VARCHAR(36)  PRIMARY KEY,
    name    VARCHAR(120) NOT NULL,
    address VARCHAR(200) NOT NULL DEFAULT '',
    active  BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE TABLE users (
    id              VARCHAR(36)  PRIMARY KEY,
    username        VARCHAR(40)  NOT NULL UNIQUE,
    name            VARCHAR(120) NOT NULL,
    password_hash   VARCHAR(200) NOT NULL,
    role            VARCHAR(20)  NOT NULL CHECK (role IN ('OWNER', 'ADMIN')),
    branch_id       VARCHAR(36) REFERENCES branches (id),
    active          BOOLEAN      NOT NULL DEFAULT TRUE,
    failed_attempts INTEGER      NOT NULL DEFAULT 0 CHECK (failed_attempts >= 0),
    locked_until_ms BIGINT,
    updated_at_ms   BIGINT       NOT NULL,
    -- An admin always has a branch; the owner never does (sees them all).
    CHECK ((role = 'ADMIN' AND branch_id IS NOT NULL) OR (role = 'OWNER' AND branch_id IS NULL))
);

CREATE TABLE sessions (
    id            VARCHAR(36) PRIMARY KEY,
    user_id       VARCHAR(36) NOT NULL REFERENCES users (id),
    token_hash    VARCHAR(64) NOT NULL UNIQUE,
    created_at_ms BIGINT      NOT NULL,
    expires_at_ms BIGINT      NOT NULL,
    revoked       BOOLEAN     NOT NULL DEFAULT FALSE,
    replaced_by   VARCHAR(36)
);
CREATE INDEX idx_sessions_user ON sessions (user_id);

CREATE TABLE stations (
    id               VARCHAR(36)  PRIMARY KEY,
    name             VARCHAR(120) NOT NULL,
    branch_id        VARCHAR(36)  NOT NULL REFERENCES branches (id),
    prefix           VARCHAR(6)   NOT NULL UNIQUE,
    secret_hash      VARCHAR(64)  NOT NULL,
    revoked          BOOLEAN      NOT NULL DEFAULT FALSE,
    registered_at_ms BIGINT       NOT NULL,
    last_sync_at_ms  BIGINT
);

-- Insert only: the application never updates or deletes the audit log.
CREATE TABLE audit_log (
    id             VARCHAR(36)   PRIMARY KEY,
    occurred_at_ms BIGINT        NOT NULL,
    user_id        VARCHAR(36),
    branch_id      VARCHAR(36),
    action         VARCHAR(40)   NOT NULL,
    entity         VARCHAR(40)   NOT NULL,
    entity_id      VARCHAR(36),
    detail         VARCHAR(1000) NOT NULL DEFAULT ''
);
CREATE INDEX idx_audit_log_occurred ON audit_log (occurred_at_ms DESC);
