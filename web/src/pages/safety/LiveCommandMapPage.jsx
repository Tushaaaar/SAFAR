import React, { useCallback, useEffect, useState } from 'react';
import { CircleMarker, MapContainer, Popup, TileLayer } from 'react-leaflet';
import { fetchSafetyIncidents, triggerDevTestAlert } from '../../api/safetyApi';
import { fetchActiveSafetyTrips, fetchSafetyRiskZones } from '../../api/tripApi';
import { createSafetyStompClient } from '../../api/wsClient';
import IncidentDrawer from '../../components/IncidentDrawer';
import RiskZoneLayer from '../../components/RiskZoneLayer';
import RouteLayer from '../../components/RouteLayer';
import StatusBadge from '../../components/StatusBadge';
import { emitToast } from '../../components/ToastHost';
import { DEMO_MODE } from '../../utils/appMode';
import { TILE_ATTRIBUTION, TILE_URL } from '../../utils/mapTiles';

const SHILLONG_CENTER = [25.5788, 91.8933];
const CRITICAL_TYPES = new Set(['SOS_POLICE', 'SOS_AMBULANCE', 'SILENT_DISTRESS', 'PIN_LOCKOUT_ALERT']);

export default function LiveCommandMapPage() {
  const [wsStatus, setWsStatus] = useState('RECONNECTING');
  const [alerts, setAlerts] = useState([]);
  const [activeTrips, setActiveTrips] = useState([]);
  const [riskZones, setRiskZones] = useState([]);
  const [selectedIncidentId, setSelectedIncidentId] = useState(null);
  const [sendingDemo, setSendingDemo] = useState(false);

  const loadCommandSnapshot = useCallback(async () => {
    const [incRows, tripRows, zoneRows] = await Promise.all([
      fetchSafetyIncidents().catch(() => []),
      fetchActiveSafetyTrips().catch(() => []),
      fetchSafetyRiskZones().catch(() => []),
    ]);
    setAlerts(Array.isArray(incRows) ? incRows : []);
    setActiveTrips(Array.isArray(tripRows) ? tripRows : []);
    setRiskZones(Array.isArray(zoneRows) ? zoneRows : []);
  }, []);

  useEffect(() => {
    loadCommandSnapshot();
    const client = createSafetyStompClient({
      onStatusChange: (status) => setWsStatus(status),
      onAlert: (incoming) => {
        setAlerts((prev) => {
          const filtered = prev.filter((a) => a.incidentId !== incoming.incidentId);
          return [incoming, ...filtered].slice(0, 60);
        });
        emitToast(
          `Incoming ${incoming.type}: ${incoming.touristName || incoming.touristCode || 'Corridor Alert'}`,
          CRITICAL_TYPES.has(incoming.type) ? 'danger' : 'ok'
        );
      },
    });
    return () => {
      client.deactivate();
    };
  }, [loadCommandSnapshot]);

  const handleTestAlert = async () => {
    setSendingDemo(true);
    try {
      await triggerDevTestAlert({
        type: 'SOS_POLICE',
        lat: 25.5788,
        lng: 91.8933,
        note: 'Shillong Command Center live STOMP verification (<1s)',
      });
      emitToast('Dispatched live SOS_POLICE probe over STOMP /topic/safety/alerts.');
    } catch {
      emitToast('Dev STOMP probe endpoint unavailable in active profile.', 'danger');
    } finally {
      setSendingDemo(false);
    }
  };

  const criticalCount = alerts.filter((a) => CRITICAL_TYPES.has(a.type)).length;

  return (
    <div className="page-shell">
      <div className="workspace-hero">
        <div>
          <div className="eyebrow">MEGHALAYA TOURIST POLICE TACTICAL DECK · 24X7 CORRIDOR WATCH</div>
          <h2 style={{ margin: 0 }}>Live Corridor Command Map &amp; Real-Time STOMP Feed</h2>
          <div style={{ color: 'var(--muted)', fontSize: '0.88rem', marginTop: '0.2rem' }}>
            Guwahati · Nongpoh · Shillong · Mawkdok · Cherrapunji — Sub-second emergency telemetry, Dual-PIN coercion alerts (`SEC-4`), and active corridor cabs.
          </div>
        </div>
        <div style={{ display: 'flex', alignItems: 'center', gap: '0.6rem', flexWrap: 'wrap' }}>
          <span className={wsStatus === 'LIVE' ? 'badge badge-ok' : 'badge badge-warn'}>
            {wsStatus === 'LIVE' && <span className="pulse-dot" />}
            {wsStatus === 'LIVE' ? 'STOMP LIVE' : 'RECONNECTING'}
          </span>
          <button type="button" className="btn btn-outline" onClick={loadCommandSnapshot}>
            Refresh Feed
          </button>
          {DEMO_MODE && (
            <button type="button" className="btn" onClick={handleTestAlert} disabled={sendingDemo}>
              {sendingDemo ? 'Sending Probe...' : 'Test Live STOMP SOS'}
            </button>
          )}
        </div>
      </div>

      <div className="hud-ribbon">
        <div className="kpi-card">
          <div className="kpi-label">WebSocket Broker (`/ws`)</div>
          <div className="kpi-value" style={{ color: wsStatus === 'LIVE' ? 'var(--ok)' : 'var(--warn)' }}>
            {wsStatus}
          </div>
        </div>
        <div className="kpi-card">
          <div className="kpi-label">Critical SOS / Coercion</div>
          <div className="kpi-value" style={{ color: criticalCount > 0 ? 'var(--danger)' : 'var(--ok)' }}>
            {criticalCount}
          </div>
        </div>
        <div className="kpi-card">
          <div className="kpi-label">Monitored Corridor Fleet</div>
          <div className="kpi-value" style={{ color: 'var(--brand)' }}>{activeTrips.length}</div>
        </div>
        <div className="kpi-card">
          <div className="kpi-label">Active Hazard Geofences</div>
          <div className="kpi-value" style={{ color: 'var(--warn)' }}>{riskZones.length}</div>
        </div>
      </div>

      <div className="command-grid">
        <div className="card" style={{ padding: 0, overflow: 'hidden', minHeight: 540 }}>
          <MapContainer center={SHILLONG_CENTER} zoom={10} style={{ width: '100%', height: '100%', minHeight: 540 }}>
            <TileLayer attribution={TILE_ATTRIBUTION} url={TILE_URL} />

            <RiskZoneLayer zones={riskZones} />

            {activeTrips.map((entry) => (
              <RouteLayer key={entry.trip?.tripId} trip={entry.trip} telemetry={entry.telemetry} />
            ))}

            {alerts
              .filter((a) => typeof a.lat === 'number' && typeof a.lng === 'number')
              .map((alert) => {
                const isCritical = CRITICAL_TYPES.has(alert.type);
                return (
                  <CircleMarker
                    key={alert.incidentId}
                    center={[alert.lat, alert.lng]}
                    radius={11}
                    eventHandlers={{
                      click: () => setSelectedIncidentId(alert.incidentId),
                    }}
                    pathOptions={{
                      color: isCritical ? '#dc2626' : '#d97706',
                      fillColor: isCritical ? '#ef4444' : '#f59e0b',
                      fillOpacity: 0.88,
                    }}
                  >
                    <Popup>
                      <strong>{alert.type}</strong> ({alert.severity})
                      <br />
                      {alert.touristName || alert.touristCode}
                      <br />
                      {alert.summaryNote}
                    </Popup>
                  </CircleMarker>
                );
              })}
          </MapContainer>
        </div>

        <div className="card" style={{ display: 'flex', flexDirection: 'column', gap: '0.75rem', maxHeight: 560, overflowY: 'auto' }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
            <div>
              <div className="eyebrow" style={{ marginBottom: 0 }}>PRIORITY TRIAGE QUEUE</div>
              <h3 style={{ margin: 0 }}>Live Alert Stream</h3>
            </div>
            <span className="badge badge-neutral">{alerts.length} Active</span>
          </div>

          {alerts.length === 0 ? (
            <p style={{ color: 'var(--muted)', fontSize: '0.88rem' }}>
              Listening on <code>/topic/safety/alerts</code>. Click any incoming alert to open the Officer Dual-PIN &amp; Patrol Dispatch Dossier.
            </p>
          ) : (
            alerts.map((alert) => {
              const isCritical = CRITICAL_TYPES.has(alert.type);
              const isSelected = selectedIncidentId === alert.incidentId;
              return (
                <div
                  key={alert.incidentId}
                  onClick={() => setSelectedIncidentId(alert.incidentId)}
                  style={{
                    cursor: 'pointer',
                    padding: '0.85rem',
                    borderRadius: '0.65rem',
                    border: `${isSelected ? '2px' : '1px'} solid ${
                      isSelected
                        ? 'var(--brand)'
                        : isCritical
                        ? 'var(--danger-border)'
                        : 'var(--warn-border)'
                    }`,
                    background: isCritical ? 'var(--danger-bg)' : 'var(--warn-bg)',
                  }}
                >
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.35rem' }}>
                    <StatusBadge status={alert.type} />
                    <span className="mono" style={{ fontSize: '0.74rem', color: 'var(--muted)' }}>
                      {alert.createdAt ? new Date(alert.createdAt).toLocaleTimeString() : ''}
                    </span>
                  </div>
                  <div style={{ fontWeight: 700, fontSize: '0.92rem' }}>
                    {alert.touristName || 'Tourist'} (<code>{alert.touristCode || '—'}</code>)
                  </div>
                  <div style={{ fontSize: '0.82rem', color: 'var(--muted)', marginTop: '0.22rem' }}>
                    {alert.summaryNote}
                  </div>
                </div>
              );
            })
          )}
        </div>
      </div>

      <IncidentDrawer
        incidentId={selectedIncidentId}
        onClose={() => setSelectedIncidentId(null)}
        onUpdated={loadCommandSnapshot}
      />
    </div>
  );
}
