import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { CircleMarker, MapContainer, Popup, TileLayer, useMap } from 'react-leaflet';
import axiosClient from '../../api/axiosClient.js';
import { subscribeWs, WS_STATUS } from '../../api/wsClient.js';
import StatusBadge from '../../components/StatusBadge.jsx';

const SHILLONG_CENTER = [25.5788, 91.8933];

const SEVERITY_STYLE = {
  CRITICAL: { color: '#991b1b', fillColor: '#dc2626', radius: 12, badgeTone: 'red' },
  HIGH: { color: '#c2410c', fillColor: '#ea580c', radius: 10, badgeTone: 'red' },
  MEDIUM: { color: '#b45309', fillColor: '#d97706', radius: 9, badgeTone: 'amber' },
  LOW: { color: '#0369a1', fillColor: '#0284c7', radius: 8, badgeTone: 'navy' },
};

const STATUS_TONE = {
  OPEN: 'red',
  ACKNOWLEDGED: 'amber',
  RESOLVED: 'green',
};

function MapFocusController({ target }) {
  const map = useMap();

  useEffect(() => {
    if (target && Number.isFinite(target.latitude) && Number.isFinite(target.longitude)) {
      map.flyTo([target.latitude, target.longitude], Math.max(map.getZoom(), 14), {
        duration: 0.6,
      });
    }
  }, [map, target]);

  return null;
}

function formatTimestamp(iso) {
  if (!iso) return '—';
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return String(iso);
  return date.toLocaleString(undefined, {
    month: 'short',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
  });
}

function normalizeIncidentFromBroadcast(msg) {
  return {
    id: msg.incidentId,
    incidentType: msg.incidentType,
    title: msg.title,
    description: msg.description || null,
    latitude: msg.latitude,
    longitude: msg.longitude,
    severity: msg.severity,
    status: msg.status,
    location: msg.location,
    reportedBy: msg.reportedBy || 'realtime-stream',
    createdAt: msg.timestamp,
    updatedAt: msg.timestamp,
    resolvedAt: msg.status === 'RESOLVED' ? msg.timestamp : null,
  };
}

export default function LiveCommandMapPage() {
  const [incidents, setIncidents] = useState([]);
  const [alerts, setAlerts] = useState([]);
  const [selectedId, setSelectedId] = useState(null);
  const [wsStatus, setWsStatus] = useState(WS_STATUS.DISCONNECTED);
  const [wsError, setWsError] = useState(null);

  const [loading, setLoading] = useState(true);
  const [apiError, setApiError] = useState(null);
  const [actionBusyId, setActionBusyId] = useState(null);
  const [testAlertBusy, setTestAlertBusy] = useState(false);

  const [statusFilter, setStatusFilter] = useState('ALL');
  const [severityFilter, setSeverityFilter] = useState('ALL');

  const fetchIncidents = useCallback(async () => {
    setLoading(true);
    setApiError(null);
    try {
      const response = await axiosClient.get('/api/safety/incidents');
      const list = Array.isArray(response.data) ? response.data : [];
      setIncidents(list);
      setSelectedId((prev) => prev || list[0]?.id || null);
    } catch (err) {
      const msg = err?.response?.data?.message || err?.message || 'Failed to load incidents';
      setApiError(msg);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchIncidents();
  }, [fetchIncidents]);

  useEffect(() => {
    const unsubscribe = subscribeWs({
      onStatusChange: (status) => {
        setWsStatus(status);
        if (status === WS_STATUS.LIVE) {
          setWsError(null);
        }
      },
      onError: (errMsg) => {
        setWsError(errMsg);
      },
      onIncident: (msg) => {
        if (!msg?.incidentId) return;
        setIncidents((prev) => {
          const idx = prev.findIndex((item) => item.id === msg.incidentId);
          if (idx === -1) {
            const created = normalizeIncidentFromBroadcast(msg);
            return [created, ...prev];
          }
          const updated = {
            ...prev[idx],
            status: msg.status || prev[idx].status,
            severity: msg.severity || prev[idx].severity,
            location: msg.location ?? prev[idx].location,
            updatedAt: msg.timestamp || prev[idx].updatedAt,
            resolvedAt: msg.status === 'RESOLVED' ? (msg.timestamp || new Date().toISOString()) : prev[idx].resolvedAt,
          };
          const next = [...prev];
          next[idx] = updated;
          return next;
        });
        setSelectedId((prev) => prev || msg.incidentId);
      },
      onAlert: (msg) => {
        if (!msg?.incidentId) return;
        const alertItem = {
          key: `${msg.incidentId}-${msg.timestamp || Date.now()}`,
          incidentId: msg.incidentId,
          eventType: msg.eventType || 'ALERT',
          incidentType: msg.incidentType || 'ALERT',
          title: msg.title || 'Safety Alert',
          severity: msg.severity || 'HIGH',
          status: msg.status || 'OPEN',
          location: msg.location || 'Shillong Sector',
          latitude: msg.latitude,
          longitude: msg.longitude,
          timestamp: msg.timestamp || new Date().toISOString(),
        };
        setAlerts((prev) => [alertItem, ...prev].slice(0, 30));
      },
    });

    return () => {
      unsubscribe();
    };
  }, []);

  const filteredIncidents = useMemo(() => {
    return incidents.filter((item) => {
      if (statusFilter !== 'ALL' && item.status !== statusFilter) return false;
      if (severityFilter !== 'ALL' && item.severity !== severityFilter) return false;
      return true;
    });
  }, [incidents, statusFilter, severityFilter]);

  const selectedIncident = useMemo(() => {
    return incidents.find((item) => item.id === selectedId) || filteredIncidents[0] || null;
  }, [incidents, filteredIncidents, selectedId]);

  const counts = useMemo(() => {
    return incidents.reduce(
      (acc, item) => {
        acc.total += 1;
        if (item.status === 'OPEN') acc.open += 1;
        else if (item.status === 'ACKNOWLEDGED') acc.acknowledged += 1;
        else if (item.status === 'RESOLVED') acc.resolved += 1;
        return acc;
      },
      { total: 0, open: 0, acknowledged: 0, resolved: 0 }
    );
  }, [incidents]);

  const handleTransition = async (incidentId, action) => {
    setActionBusyId(incidentId);
    setApiError(null);
    try {
      const response = await axiosClient.post(`/api/safety/incidents/${incidentId}/${action}`, {});
      const updated = response.data;
      setIncidents((prev) => prev.map((item) => (item.id === updated.id ? updated : item)));
    } catch (err) {
      const msg = err?.response?.data?.message || err?.message || `Failed to ${action} incident`;
      setApiError(msg);
    } finally {
      setActionBusyId(null);
    }
  };

  const handleTriggerTestAlert = async () => {
    setTestAlertBusy(true);
    setApiError(null);
    try {
      await axiosClient.post('/api/dev/test-alert');
    } catch (err) {
      const msg = err?.response?.data?.message || err?.message || 'Failed to trigger dev test alert';
      setApiError(msg);
    } finally {
      setTestAlertBusy(false);
    }
  };

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '1rem' }}>
      <style>{`
        .safar-cmd-grid {
          display: grid;
          grid-template-columns: minmax(0, 7fr) minmax(320px, 3fr);
          gap: 1rem;
          align-items: start;
        }
        .safar-cmd-stats {
          display: grid;
          grid-template-columns: repeat(4, minmax(0, 1fr));
          gap: 0.75rem;
        }
        .safar-cmd-map-wrap {
          height: 540px;
          border-radius: 10px;
          overflow: hidden;
          border: 1px solid var(--safar-border);
        }
        .safar-cmd-list {
          max-height: 290px;
          overflow-y: auto;
          display: flex;
          flex-direction: column;
          gap: 0.5rem;
        }
        @media (max-width: 1024px) {
          .safar-cmd-grid {
            grid-template-columns: 1fr;
          }
          .safar-cmd-map-wrap {
            height: 400px;
          }
        }
        @media (max-width: 640px) {
          .safar-cmd-stats {
            grid-template-columns: repeat(2, minmax(0, 1fr));
          }
        }
      `}</style>

      {/* Header */}
      <section className="safar-card" style={{ padding: '1.15rem 1.35rem' }}>
        <div className="safar-page-header" style={{ marginBottom: '0.85rem' }}>
          <div>
            <p className="safar-eyebrow">SAFAR · Safety Command Centre</p>
            <h1 className="safar-h1">Live Safety Command Map</h1>
            <p className="safar-lead">
              Real-time STOMP incident telemetry and response dispatch — Shillong Command Sector.
            </p>
          </div>
          <div style={{ display: 'flex', alignItems: 'center', gap: '0.6rem', flexWrap: 'wrap' }}>
            <StatusBadge status={wsStatus} label={`WS: ${wsStatus}`} />
            <button
              type="button"
              className="safar-btn safar-btn-outline"
              onClick={fetchIncidents}
              disabled={loading}
            >
              {loading ? 'Refreshing…' : 'Refresh'}
            </button>
            <button
              type="button"
              className="safar-btn safar-btn-primary"
              onClick={handleTriggerTestAlert}
              disabled={testAlertBusy}
            >
              {testAlertBusy ? 'Sending Alert…' : 'Trigger Test Alert'}
            </button>
          </div>
        </div>

        {/* Summary KPI Strip */}
        <div className="safar-cmd-stats">
          <div style={{ padding: '0.65rem 0.85rem', borderRadius: 8, background: '#f8fafc', border: '1px solid var(--safar-border)' }}>
            <div className="safar-eyebrow" style={{ marginBottom: 2 }}>Total Incidents</div>
            <div className="safar-mono" style={{ fontSize: '1.35rem', fontWeight: 700, color: 'var(--safar-navy)' }}>{counts.total}</div>
          </div>
          <div style={{ padding: '0.65rem 0.85rem', borderRadius: 8, background: 'var(--safar-red-bg)', border: '1px solid var(--safar-red-border)' }}>
            <div className="safar-eyebrow" style={{ marginBottom: 2, color: 'var(--safar-red)' }}>Open</div>
            <div className="safar-mono" style={{ fontSize: '1.35rem', fontWeight: 700, color: 'var(--safar-red)' }}>{counts.open}</div>
          </div>
          <div style={{ padding: '0.65rem 0.85rem', borderRadius: 8, background: 'var(--safar-amber-bg)', border: '1px solid var(--safar-amber-border)' }}>
            <div className="safar-eyebrow" style={{ marginBottom: 2, color: 'var(--safar-amber)' }}>Acknowledged</div>
            <div className="safar-mono" style={{ fontSize: '1.35rem', fontWeight: 700, color: 'var(--safar-amber)' }}>{counts.acknowledged}</div>
          </div>
          <div style={{ padding: '0.65rem 0.85rem', borderRadius: 8, background: 'var(--safar-green-bg)', border: '1px solid var(--safar-green-border)' }}>
            <div className="safar-eyebrow" style={{ marginBottom: 2, color: 'var(--safar-green)' }}>Resolved</div>
            <div className="safar-mono" style={{ fontSize: '1.35rem', fontWeight: 700, color: 'var(--safar-green)' }}>{counts.resolved}</div>
          </div>
        </div>

        {(apiError || wsError) && (
          <div
            role="alert"
            style={{
              marginTop: '0.85rem',
              padding: '0.65rem 0.9rem',
              borderRadius: 7,
              background: 'var(--safar-red-bg)',
              border: '1px solid var(--safar-red-border)',
              color: 'var(--safar-red)',
              fontSize: '0.86rem',
              fontWeight: 600,
            }}
          >
            {apiError || `WebSocket notice: ${wsError}`}
          </div>
        )}
      </section>

      {/* Main 70/30 Command Layout */}
      <div className="safar-cmd-grid">
        {/* Left: Live Map + Selected Incident Detail */}
        <div style={{ display: 'flex', flexDirection: 'column', gap: '1rem' }}>
          <section className="safar-card" style={{ padding: '0.9rem' }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.65rem', flexWrap: 'wrap', gap: '0.5rem' }}>
              <div style={{ fontWeight: 700, color: 'var(--safar-navy)', fontSize: '0.95rem' }}>
                Tactical Incident Map (Shillong)
              </div>
              <div style={{ display: 'flex', gap: '0.5rem', alignItems: 'center', flexWrap: 'wrap' }}>
                <select
                  aria-label="Filter by status"
                  className="safar-select"
                  style={{ width: 'auto', padding: '0.35rem 0.6rem', fontSize: '0.82rem' }}
                  value={statusFilter}
                  onChange={(e) => setStatusFilter(e.target.value)}
                >
                  <option value="ALL">All Statuses</option>
                  <option value="OPEN">OPEN</option>
                  <option value="ACKNOWLEDGED">ACKNOWLEDGED</option>
                  <option value="RESOLVED">RESOLVED</option>
                </select>
                <select
                  aria-label="Filter by severity"
                  className="safar-select"
                  style={{ width: 'auto', padding: '0.35rem 0.6rem', fontSize: '0.82rem' }}
                  value={severityFilter}
                  onChange={(e) => setSeverityFilter(e.target.value)}
                >
                  <option value="ALL">All Severities</option>
                  <option value="CRITICAL">CRITICAL</option>
                  <option value="HIGH">HIGH</option>
                  <option value="MEDIUM">MEDIUM</option>
                  <option value="LOW">LOW</option>
                </select>
              </div>
            </div>

            <div className="safar-cmd-map-wrap">
              <MapContainer
                center={SHILLONG_CENTER}
                zoom={13}
                style={{ height: '100%', width: '100%' }}
                scrollWheelZoom
              >
                <TileLayer
                  attribution="&copy; OpenStreetMap contributors"
                  url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
                />
                <MapFocusController target={selectedIncident} />

                {filteredIncidents.map((inc) => {
                  const sev = SEVERITY_STYLE[inc.severity] || SEVERITY_STYLE.MEDIUM;
                  const isResolved = inc.status === 'RESOLVED';
                  const isSelected = selectedIncident?.id === inc.id;

                  return (
                    <CircleMarker
                      key={inc.id}
                      center={[inc.latitude, inc.longitude]}
                      radius={isSelected ? sev.radius + 3 : sev.radius}
                      pathOptions={{
                        color: isResolved ? '#475569' : sev.color,
                        fillColor: isResolved ? '#94a3b8' : sev.fillColor,
                        fillOpacity: isResolved ? 0.45 : 0.8,
                        weight: isSelected ? 3 : 2,
                      }}
                      eventHandlers={{
                        click: () => setSelectedId(inc.id),
                      }}
                    >
                      <Popup>
                        <div style={{ minWidth: 190 }}>
                          <div style={{ fontWeight: 700, marginBottom: 4 }}>{inc.title}</div>
                          <div style={{ fontSize: '0.8rem', color: '#475569', marginBottom: 4 }}>
                            {inc.incidentType} · {inc.severity} · {inc.status}
                          </div>
                          <div style={{ fontSize: '0.8rem' }}>{inc.location || 'Location unspecified'}</div>
                        </div>
                      </Popup>
                    </CircleMarker>
                  );
                })}
              </MapContainer>
            </div>
          </section>

          {/* Selected Incident Detail Card */}
          <section className="safar-card" style={{ padding: '1.1rem 1.25rem' }}>
            <div className="safar-eyebrow">Selected Incident Detail</div>
            {!selectedIncident ? (
              <p className="safar-lead">
                {loading
                  ? 'Loading incident telemetry…'
                  : 'No incidents selected. Select a marker on the map or trigger a test alert.'}
              </p>
            ) : (
              <div style={{ display: 'flex', flexDirection: 'column', gap: '0.75rem' }}>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', gap: '0.75rem', flexWrap: 'wrap' }}>
                  <div>
                    <h2 style={{ margin: 0, fontSize: '1.12rem', color: 'var(--safar-navy)' }}>
                      {selectedIncident.title}
                    </h2>
                    <div className="safar-mono" style={{ fontSize: '0.76rem', color: 'var(--safar-muted)', marginTop: 2 }}>
                      ID: {selectedIncident.id}
                    </div>
                  </div>
                  <div style={{ display: 'flex', gap: '0.45rem', flexWrap: 'wrap' }}>
                    <StatusBadge
                      status={selectedIncident.severity}
                      label={selectedIncident.severity}
                    />
                    <span className={`safar-badge safar-badge--${STATUS_TONE[selectedIncident.status] || 'navy'}`}>
                      <span className="safar-badge-dot" aria-hidden="true" />
                      {selectedIncident.status}
                    </span>
                  </div>
                </div>

                <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 1fr))', gap: '0.65rem', fontSize: '0.86rem' }}>
                  <div>
                    <span style={{ color: 'var(--safar-muted)' }}>Type: </span>
                    <strong className="safar-mono">{selectedIncident.incidentType}</strong>
                  </div>
                  <div>
                    <span style={{ color: 'var(--safar-muted)' }}>Location: </span>
                    <strong>{selectedIncident.location || 'Unspecified'}</strong>
                  </div>
                  <div>
                    <span style={{ color: 'var(--safar-muted)' }}>Coordinates: </span>
                    <strong className="safar-mono">
                      {Number(selectedIncident.latitude).toFixed(4)}, {Number(selectedIncident.longitude).toFixed(4)}
                    </strong>
                  </div>
                  <div>
                    <span style={{ color: 'var(--safar-muted)' }}>Reported: </span>
                    <strong>{formatTimestamp(selectedIncident.createdAt)}</strong>
                  </div>
                </div>

                {selectedIncident.description && (
                  <p style={{ margin: 0, fontSize: '0.88rem', color: 'var(--safar-ink)', background: '#f8fafc', padding: '0.65rem 0.8rem', borderRadius: 6, border: '1px solid var(--safar-border)' }}>
                    {selectedIncident.description}
                  </p>
                )}

                <div style={{ display: 'flex', gap: '0.6rem', flexWrap: 'wrap' }}>
                  {selectedIncident.status === 'OPEN' && (
                    <button
                      type="button"
                      className="safar-btn safar-btn-outline"
                      disabled={actionBusyId === selectedIncident.id}
                      onClick={() => handleTransition(selectedIncident.id, 'acknowledge')}
                    >
                      {actionBusyId === selectedIncident.id ? 'Updating…' : 'Acknowledge Incident'}
                    </button>
                  )}
                  {selectedIncident.status !== 'RESOLVED' && (
                    <button
                      type="button"
                      className="safar-btn safar-btn-primary"
                      disabled={actionBusyId === selectedIncident.id}
                      onClick={() => handleTransition(selectedIncident.id, 'resolve')}
                    >
                      {actionBusyId === selectedIncident.id ? 'Updating…' : 'Mark Resolved'}
                    </button>
                  )}
                </div>
              </div>
            )}
          </section>
        </div>

        {/* Right: Live Alert Panel + Incident Queue */}
        <div style={{ display: 'flex', flexDirection: 'column', gap: '1rem' }}>
          {/* Live Alert Panel */}
          <section className="safar-card" style={{ padding: '1rem' }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.65rem' }}>
              <div>
                <div className="safar-eyebrow" style={{ marginBottom: 0 }}>STOMP /topic/alerts</div>
                <h2 style={{ margin: 0, fontSize: '1rem', color: 'var(--safar-navy)' }}>Live Alert Feed</h2>
              </div>
              <StatusBadge status={wsStatus} label={wsStatus} />
            </div>

            {alerts.length === 0 ? (
              <div style={{ padding: '1rem', textAlign: 'center', color: 'var(--safar-muted)', fontSize: '0.85rem', background: '#f8fafc', borderRadius: 8, border: '1px dashed var(--safar-border)' }}>
                Waiting for live alerts on <code className="safar-mono">/topic/alerts</code>. Use <strong>Trigger Test Alert</strong> to verify real-time delivery.
              </div>
            ) : (
              <div className="safar-cmd-list">
                {alerts.map((alert) => (
                  <button
                    key={alert.key}
                    type="button"
                    onClick={() => setSelectedId(alert.incidentId)}
                    style={{
                      textAlign: 'left',
                      padding: '0.65rem 0.75rem',
                      borderRadius: 8,
                      border: '1px solid var(--safar-red-border)',
                      background: 'var(--safar-red-bg)',
                      cursor: 'pointer',
                    }}
                  >
                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '0.4rem' }}>
                      <span className="safar-mono" style={{ fontSize: '0.75rem', fontWeight: 700, color: 'var(--safar-red)' }}>
                        {alert.incidentType} · {alert.severity}
                      </span>
                      <span className="safar-mono" style={{ fontSize: '0.7rem', color: 'var(--safar-muted)' }}>
                        {formatTimestamp(alert.timestamp)}
                      </span>
                    </div>
                    <div style={{ fontWeight: 600, fontSize: '0.86rem', color: 'var(--safar-ink)', marginTop: 2 }}>
                      {alert.location}
                    </div>
                    <div className="safar-mono" style={{ fontSize: '0.7rem', color: 'var(--safar-muted)', marginTop: 2 }}>
                      ID: {String(alert.incidentId).slice(0, 8)}…
                    </div>
                  </button>
                ))}
              </div>
            )}
          </section>

          {/* Incident Queue */}
          <section className="safar-card" style={{ padding: '1rem' }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.65rem' }}>
              <div>
                <div className="safar-eyebrow" style={{ marginBottom: 0 }}>Active Queue</div>
                <h2 style={{ margin: 0, fontSize: '1rem', color: 'var(--safar-navy)' }}>
                  Incidents ({filteredIncidents.length})
                </h2>
              </div>
            </div>

            {loading ? (
              <div style={{ padding: '1rem', textAlign: 'center', color: 'var(--safar-muted)', fontSize: '0.86rem' }}>
                Loading incidents…
              </div>
            ) : filteredIncidents.length === 0 ? (
              <div style={{ padding: '1rem', textAlign: 'center', color: 'var(--safar-muted)', fontSize: '0.85rem', background: '#f8fafc', borderRadius: 8, border: '1px dashed var(--safar-border)' }}>
                No incidents match the current filter.
              </div>
            ) : (
              <div className="safar-cmd-list">
                {filteredIncidents.map((inc) => {
                  const isSelected = selectedIncident?.id === inc.id;
                  const tone = STATUS_TONE[inc.status] || 'navy';
                  return (
                    <button
                      key={inc.id}
                      type="button"
                      onClick={() => setSelectedId(inc.id)}
                      style={{
                        textAlign: 'left',
                        padding: '0.65rem 0.75rem',
                        borderRadius: 8,
                        border: isSelected ? '2px solid var(--safar-navy)' : '1px solid var(--safar-border)',
                        background: isSelected ? '#f0f6fc' : '#ffffff',
                        cursor: 'pointer',
                      }}
                    >
                      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '0.4rem' }}>
                        <span style={{ fontWeight: 700, fontSize: '0.86rem', color: 'var(--safar-navy)' }}>
                          {inc.title}
                        </span>
                        <span className={`safar-badge safar-badge--${tone}`} style={{ fontSize: '0.66rem', padding: '0.12rem 0.45rem' }}>
                          {inc.status}
                        </span>
                      </div>
                      <div style={{ fontSize: '0.78rem', color: 'var(--safar-muted)', marginTop: 3 }}>
                        <span className="safar-mono">{inc.incidentType}</span> · {inc.severity} · {inc.location || 'Shillong'}
                      </div>
                      <div className="safar-mono" style={{ fontSize: '0.7rem', color: 'var(--safar-muted)', marginTop: 2 }}>
                        {formatTimestamp(inc.createdAt)}
                      </div>
                    </button>
                  );
                })}
              </div>
            )}
          </section>
        </div>
      </div>
    </div>
  );
}
