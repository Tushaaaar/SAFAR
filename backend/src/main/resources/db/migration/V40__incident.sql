CREATE TABLE IF NOT EXISTS incidents (
    id UUID PRIMARY KEY,
    tourist_id UUID NOT NULL,
    trip_id UUID,
    type VARCHAR(24) NOT NULL,
    severity VARCHAR(12) NOT NULL CHECK (severity IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN' CHECK (
        status IN ('OPEN', 'CALLING', 'DISPATCHED', 'RESOLVED', 'FALSE_ALARM')
    ),
    last_point GEOMETRY(Point, 4326),
    pin_attempts INT NOT NULL DEFAULT 0,
    pin_locked BOOLEAN NOT NULL DEFAULT FALSE,
    assigned_unit VARCHAR(64),
    driver_phone VARCHAR(24),
    summary_note TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    resolved_at TIMESTAMPTZ
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_open_incident
    ON incidents (tourist_id, type)
    WHERE status IN ('OPEN', 'CALLING');

CREATE INDEX IF NOT EXISTS idx_incidents_last_point_gist
    ON incidents USING GIST (last_point);

CREATE INDEX IF NOT EXISTS idx_incidents_status_created
    ON incidents (status, created_at DESC);

CREATE TABLE IF NOT EXISTS incident_events (
    id BIGSERIAL PRIMARY KEY,
    incident_id UUID NOT NULL REFERENCES incidents(id),
    actor_user_id UUID,
    event_type VARCHAR(32) NOT NULL,
    notes TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_incident_events_incident_created
    ON incident_events (incident_id, created_at ASC);

CREATE OR REPLACE FUNCTION prevent_incident_events_mutation()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
    RAISE EXCEPTION 'incident_events is append-only';
END;
$$;

DROP TRIGGER IF EXISTS trg_incident_events_immutable ON incident_events;
CREATE TRIGGER trg_incident_events_immutable
BEFORE UPDATE OR DELETE ON incident_events
FOR EACH ROW
EXECUTE FUNCTION prevent_incident_events_mutation();
