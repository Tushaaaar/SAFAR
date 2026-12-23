-- SAFAR Member 3 Day 1. Confirm V30 is unused and PostGIS is enabled before applying.
CREATE EXTENSION IF NOT EXISTS postgis;

CREATE TABLE IF NOT EXISTS trips (
    id UUID PRIMARY KEY,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    route geometry(LineString, 4326),
    last_ping_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS location_pings (
    id BIGSERIAL PRIMARY KEY,
    client_ping_id UUID NOT NULL UNIQUE,
    trip_id UUID NULL REFERENCES trips(id) ON DELETE SET NULL,
    recorded_at TIMESTAMPTZ NOT NULL,
    received_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    accuracy_m DOUBLE PRECISION,
    speed_mps DOUBLE PRECISION,
    location geometry(Point, 4326) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_location_pings_trip_recorded
    ON location_pings(trip_id, recorded_at DESC);
CREATE INDEX IF NOT EXISTS idx_location_pings_location_gist
    ON location_pings USING GIST(location);

CREATE TABLE IF NOT EXISTS risk_zones (
    id UUID PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    boundary geometry(Polygon, 4326) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_risk_zones_boundary_gist
    ON risk_zones USING GIST(boundary);
