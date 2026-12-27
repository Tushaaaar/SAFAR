CREATE TABLE IF NOT EXISTS anomaly_scores (
    id BIGSERIAL PRIMARY KEY,
    trip_id UUID,
    tourist_id UUID NOT NULL,
    safety_score INT NOT NULL CHECK (safety_score BETWEEN 0 AND 100),
    engine VARCHAR(16) NOT NULL,
    factors_json JSONB NOT NULL,
    computed_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_anomaly_scores_tourist_computed
    ON anomaly_scores (tourist_id, computed_at DESC);

CREATE INDEX IF NOT EXISTS idx_anomaly_scores_trip
    ON anomaly_scores (trip_id);
