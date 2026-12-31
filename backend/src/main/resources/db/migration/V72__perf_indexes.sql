-- Production Composite Performance Indexes for Zero-Latency Corridor & Ledger Queries

CREATE INDEX IF NOT EXISTS idx_bookings_tourist_created
    ON bookings (tourist_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_bookings_org_created
    ON bookings (org_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_trips_status_started
    ON trips (status, started_at DESC);

CREATE INDEX IF NOT EXISTS idx_location_pings_trip_recorded
    ON location_pings (trip_id, recorded_at DESC);

CREATE INDEX IF NOT EXISTS idx_settlements_status_updated
    ON settlements (status, updated_at DESC);

CREATE INDEX IF NOT EXISTS idx_verif_tourist_action_valid_time
    ON verification_logs (tourist_id, action_type, result_valid, verified_at DESC);
