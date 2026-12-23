-- SAFAR Member 4: Incident Management & Immutable Audit History

CREATE TABLE incidents (
    id UUID PRIMARY KEY,
    incident_type VARCHAR(32) NOT NULL,
    title VARCHAR(160) NOT NULL,
    description TEXT,
    latitude DOUBLE PRECISION NOT NULL,
    longitude DOUBLE PRECISION NOT NULL,
    severity VARCHAR(16) NOT NULL CHECK (severity IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    status VARCHAR(16) NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'ACKNOWLEDGED', 'RESOLVED')),
    location VARCHAR(255),
    reported_by VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    resolved_at TIMESTAMPTZ
);

CREATE INDEX idx_incidents_status_created
    ON incidents (status, created_at DESC);

CREATE INDEX idx_incidents_severity_status
    ON incidents (severity, status);

CREATE INDEX idx_incidents_created_at
    ON incidents (created_at DESC);

-- Prevent duplicate open incidents with identical type, title, and coordinates
CREATE UNIQUE INDEX uq_open_incidents_type_title_coords
    ON incidents (incident_type, title, latitude, longitude)
    WHERE status = 'OPEN';

CREATE TABLE incident_events (
    id UUID PRIMARY KEY,
    incident_id UUID NOT NULL REFERENCES incidents(id),
    event_type VARCHAR(32) NOT NULL,
    event_description TEXT,
    actor VARCHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_incident_events_incident_created
    ON incident_events (incident_id, created_at ASC);

-- Enforce append-only immutability on incident_events
CREATE OR REPLACE FUNCTION prevent_incident_events_mutation()
RETURNS TRIGGER AS $$
BEGIN
    RAISE EXCEPTION 'incident_events is append-only';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_incident_events_append_only
    BEFORE UPDATE OR DELETE ON incident_events
    FOR EACH ROW
    EXECUTE FUNCTION prevent_incident_events_mutation();
