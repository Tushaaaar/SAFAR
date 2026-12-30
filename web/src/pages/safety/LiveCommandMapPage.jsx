import React, { useCallback, useEffect, useState } from 'react';
import { CircleMarker, MapContainer, Popup, TileLayer } from 'react-leaflet';
import { fetchSafetyIncidents, triggerDevTestAlert } from '../../api/safetyApi';
import { fetchActiveSafetyTrips, fetchSafetyRiskZones } from '../../api/tripApi';
import { createSafetyStompClient } from '../../api/wsClient';
import IncidentDrawer from '../../components/IncidentDrawer';
import RiskZoneLayer from '../../components/RiskZoneLayer';
import RouteLayer from '../../components/RouteLayer';
import StatusBadge from '../../components/StatusBadge';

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
    } catch {
      // Non-fatal if dev endpoint disabled in prod profile
    } finally {
      setSendingDemo(false);
    }
  };

  return (
    <div className="page-shell">
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.9rem', flexWrap: 'wrap', gap: '0.75rem' }}>
        <div>
          <h2 style={{ margin: 0 }}>SAFAR Safety &amp; Police Live Command Map</h2>
          <span style={{ color: 'var(--muted)', fontSize: '0.88rem' }}>
            Meghalaya Corridor (Shillong · Mawkdok · Cherrapunji) — Real-Time STOMP Feed, Active Trips ({activeTrips.length}) &amp; Risk Zones ({riskZones.length})
          </span>
        </div>
        <div style={{ display: 'flex', alignItems: 'center', gap: '0.6rem', flexWrap: 'wrap' }}>
          <StatusBadge status={wsStatus} label={wsStatus === 'LIVE' ? 'STOMP LIVE' : 'RECONNECTING'} />
          <button type="button" className="btn btn-outline" onClick={loadCommandSnapshot}>
            Refresh Map
          </button>
          <button type="button" className="btn btn-outline" onClick={handleTestAlert} disabled={sendingDemo}>
            {sendingDemo ? 'Sending...' : 'Test STOMP Alert'}
          </button>
        </div>
      </div>

      <div className="command-grid">
        <div className="card" style={{ padding: 0, overflow: 'hidden', minHeight: 520 }}>
          <MapContainer center={SHILLONG_CENTER} zoom={10} style={{ width: '100%', height: '100%', minHeight: 520 }}>
            <TileLayer
              attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'
              url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
            />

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
            <h3 style={{ margin: 0 }}>Live Alert Stream</h3>
            <span className="badge badge-neutral">{alerts.length} Active</span>
          </div>

          {alerts.length === 0 ? (
            <p style={{ color: 'var(--muted)', fontSize: '0.9rem' }}>
              Listening on <code>/topic/safety/alerts</code>. Click any incoming alert to open the Officer Dual-PIN &amp; Dispatch Drawer.
            </p>
          ) : (
            alerts.map((alert) => {
              const isCritical = CRITICAL_TYPES.has(alert.type);
              return (
                <div
                  key={alert.incidentId}
                  onClick={() => setSelectedIncidentId(alert.incidentId)}
                  style={{
                    cursor: 'pointer',
                    padding: '0.8rem',
                    borderRadius: '0.6rem',
                    border: `1px solid ${isCritical ? '#fecaca' : '#fde68a'}`,
                    background: isCritical ? 'var(--danger-bg)' : 'var(--warn-bg)',
                  }}
                >
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.35rem' }}>
                    <StatusBadge status={alert.type} />
                    <span style={{ fontSize: '0.76rem', color: 'var(--muted)' }}>
                      {alert.createdAt ? new Date(alert.createdAt).toLocaleTimeString() : ''}
                    </span>
                  </div>
                  <div style={{ fontWeight: 700, fontSize: '0.92rem' }}>
                    {alert.touristName || 'Tourist'} ({alert.touristCode || '—'})
                  </div>
                  <div style={{ fontSize: '0.83rem', color: 'var(--muted)', marginTop: '0.2rem' }}>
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
