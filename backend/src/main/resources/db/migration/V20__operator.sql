CREATE TABLE IF NOT EXISTS verification_logs (
    id UUID PRIMARY KEY,
    tourist_id UUID,
    scanned_code VARCHAR(32),
    operator_user_id UUID NOT NULL,
    action_type VARCHAR(24) NOT NULL CHECK (
        action_type IN ('HOTEL_CHECKIN', 'CAB_BOARDING', 'BIKE_RENTAL', 'GENERAL_VERIFY')
    ),
    verification_method VARCHAR(16) NOT NULL CHECK (
        verification_method IN ('QR_SIGNED', 'MANUAL_CODE')
    ),
    result_valid BOOLEAN NOT NULL,
    failure_reason VARCHAR(32),
    otp_verified BOOLEAN NOT NULL DEFAULT FALSE,
    verified_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_verification_logs_tourist_time
    ON verification_logs (tourist_id, verified_at DESC);

CREATE INDEX IF NOT EXISTS idx_verification_logs_operator_time
    ON verification_logs (operator_user_id, verified_at DESC);

CREATE TABLE IF NOT EXISTS otp_challenges (
    id UUID PRIMARY KEY,
    tourist_id UUID NOT NULL,
    operator_user_id UUID NOT NULL,
    purpose VARCHAR(24) NOT NULL DEFAULT 'BIKE_RENTAL',
    code_hash VARCHAR(100) NOT NULL,
    plain_for_tourist_encrypted TEXT NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    attempts INT NOT NULL DEFAULT 0,
    consumed BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_otp_challenges_tourist
    ON otp_challenges (tourist_id, created_at DESC);
