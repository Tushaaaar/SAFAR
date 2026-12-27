CREATE TABLE IF NOT EXISTS users (
    id UUID PRIMARY KEY,
    username VARCHAR(64) UNIQUE NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    role VARCHAR(16) NOT NULL CHECK (role IN ('TOURIST', 'OPERATOR', 'SAFETY')),
    sub_role VARCHAR(16),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS tourist_profiles (
    id UUID PRIMARY KEY,
    user_id UUID UNIQUE NOT NULL REFERENCES users(id),
    tourist_code VARCHAR(24) UNIQUE NOT NULL,
    full_name VARCHAR(120) NOT NULL,
    nationality CHAR(2) NOT NULL,
    is_foreign BOOLEAN NOT NULL,
    doc_type VARCHAR(16) NOT NULL,
    doc_number_encrypted TEXT NOT NULL,
    doc_blind_index CHAR(64) NOT NULL,
    photo_url TEXT,
    phone VARCHAR(24) NOT NULL,
    emergency_contact VARCHAR(24),
    safe_pin_hash VARCHAR(100) NOT NULL,
    distress_pin_hash VARCHAR(100) NOT NULL,
    tracking_consent BOOLEAN NOT NULL DEFAULT FALSE,
    consent_at TIMESTAMPTZ,
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'REVOKED', 'LOST', 'EXPIRED')),
    expires_at TIMESTAMPTZ NOT NULL,
    record_hash CHAR(64) NOT NULL,
    chain_sync_status VARCHAR(16) NOT NULL DEFAULT 'PENDING' CHECK (chain_sync_status IN ('PENDING', 'ANCHORED', 'FAILED')),
    blockchain_tx_hash VARCHAR(80),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_active_doc_blind_idx
    ON tourist_profiles (doc_blind_index)
    WHERE status = 'ACTIVE';
