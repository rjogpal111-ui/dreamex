-- Phase 1 baseline: proves Flyway migrations run against MySQL.
-- Feature tables (users, videos, follows, ...) arrive in later migrations.
CREATE TABLE app_metadata (
    meta_key   VARCHAR(100) NOT NULL PRIMARY KEY,
    meta_value VARCHAR(255) NOT NULL,
    updated_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO app_metadata (meta_key, meta_value) VALUES ('schema_phase', '1');
