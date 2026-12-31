CREATE TABLE IF NOT EXISTS revoked_tokens (
    token_sha256 VARCHAR(64) PRIMARY KEY,
    expires_at   TIMESTAMPTZ NOT NULL,
    revoked_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_revoked_tokens_expires_at
    ON revoked_tokens (expires_at);

CREATE TABLE IF NOT EXISTS login_rate_limits (
    ip_key            VARCHAR(64) PRIMARY KEY,
    window_started_at TIMESTAMPTZ NOT NULL,
    attempt_count     INT         NOT NULL
);
