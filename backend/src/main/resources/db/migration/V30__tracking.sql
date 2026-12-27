CREATE TABLE IF NOT EXISTS trips (
    id UUID PRIMARY KEY,
    tourist_id UUID NOT NULL,
    operator_user_id UUID NOT NULL,
    booking_id UUID,
    driver_name VARCHAR(100),
    driver_phone VARCHAR(24) NOT NULL,
    vehicle_no VARCHAR(24) NOT NULL,
    assigned_route GEOMETRY(LineString, 4326) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'COMPLETED', 'CANCELLED')),
    started_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    ended_at TIMESTAMPTZ,
    last_ping_at TIMESTAMPTZ,
    off_route_since TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_trips_assigned_route_gist
    ON trips USING GIST (assigned_route);

CREATE INDEX IF NOT EXISTS idx_trips_tourist_status
    ON trips (tourist_id, status);

CREATE TABLE IF NOT EXISTS location_pings (
    id BIGSERIAL PRIMARY KEY,
    client_ping_id UUID UNIQUE NOT NULL,
    trip_id UUID REFERENCES trips(id),
    tourist_id UUID NOT NULL,
    point GEOMETRY(Point, 4326) NOT NULL,
    accuracy_m REAL,
    speed_mps REAL,
    recorded_at TIMESTAMPTZ NOT NULL,
    received_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_location_pings_point_gist
    ON location_pings USING GIST (point);

CREATE INDEX IF NOT EXISTS idx_location_pings_tourist_recorded
    ON location_pings (tourist_id, recorded_at DESC);

CREATE TABLE IF NOT EXISTS risk_zones (
    id UUID PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    severity VARCHAR(12) NOT NULL CHECK (severity IN ('LOW', 'MEDIUM', 'HIGH')),
    boundary GEOMETRY(Polygon, 4326) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_risk_zones_boundary_gist
    ON risk_zones USING GIST (boundary);
