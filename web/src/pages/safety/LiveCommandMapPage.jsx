import React, { useEffect, useState } from 'react';
import { CircleMarker, MapContainer, Popup, TileLayer } from 'react-leaflet';
import { createSafetyStompClient } from '../../api/wsClient';
import { triggerDevTestAlert } from '../../api/safetyApi';
import StatusBadge from '../../components/StatusBadge';

const SHILLONG_CENTER = [25.5788, 91.8933];
const CRITICAL_TYPES = new Set(['SOS_POLICE', 'SOS_AMBULANCE', 'SILENT_DISTRESS', 'PIN_LOCKOUT_ALERT']);

export default function LiveCommandMapPage() {
  const [wsStatus, setWsStatus] = useState('RECONNECTING');
  const [alerts, setAlerts] = useState([]);
  const [sendingDemo, setSendingDemo] = useState(false);

  useEffect(() => {
    const client = createSafetyStompClient({
      onStatusChange: (status) => setWsStatus(status),
      onAlert: (incoming) => {
        setAlerts((prev) => {
          const filtered = prev.filter((a) => a.incidentId !== incoming.incidentId);
          return [incoming, ...filtered].slice(0, 50);
        });
      },
    });
    return () => {
      client.deactivate();
    };
  }, []);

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
      // Ignored if backend not running in demo/dev profile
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
            Meghalaya Corridor (Shillong · Mawkdok · Cherrapunji) — Real-Time STOMP Feed
          </span>
        </div>
        <div style={{ display: 'flex', alignItems: 'center', gap: '0.65rem' }}>
          <StatusBadge status={wsStatus} label={wsStatus === 'LIVE' ? 'STOMP LIVE' : 'RECONNECTING'} />
          <button type="button" className="btn btn-outline" onClick={handleTestAlert} disabled={sendingDemo}>
            {sendingDemo ? 'Sending...' : 'Test STOMP Alert'}
          </button>
        </div>
      </div>

      <div className="command-grid">
        <div className="card" style={{ padding: 0, overflow: 'hidden', minHeight: 520 }}>
          <MapContainer center={SHILLONG_CENTER} zoom={12} style={{ width: '100%', height: '100%', minHeight: 520 }}>
            <TileLayer
              attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'
              url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
            />
            {alerts
              .filter((a) => typeof a.lat === 'number' && typeof a.lng === 'number')
              .map((alert) => {
                const isCritical = CRITICAL_TYPES.has(alert.type);
                return (
                  <CircleMarker
                    key={alert.incidentId}
                    center={[alert.lat, alert.lng]}
                    radius={10}
                    pathOptions={{
                      color: isCritical ? '#dc2626' : '#d97706',
                      fillColor: isCritical ? '#ef4444' : '#f59e0b',
                      fillOpacity: 0.85,
                    }}
                  >
                    <Popup>
                      <strong>{alert.type}</strong> ({alert.severity})<br />
                      {alert.touristName || alert.touristCode}<br />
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
              Listening on <code>/topic/safety/alerts</code>. Trigger SOS, Route Deviation, Signal Loss, or click &ldquo;Test STOMP Alert&rdquo;.
            </p>
          ) : (
            alerts.map((alert) => {
              const isCritical = CRITICAL_TYPES.has(alert.type);
              return (
                <div
                  key={alert.incidentId}
                  style={{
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
                  <div style={{ fontWeight: 600, fontSize: '0.92rem' }}>
                    {alert.touristName || 'Tourist'} ({alert.touristCode || '—'})
                  </div>
                  <div style={{ fontSize: '0.84rem', color: 'var(--muted)', marginTop: '0.2rem' }}>
                    {alert.summaryNote}
                  </div>
                </div>
              );
            })
          )}
        </div>
      </div>
    </div>
  );
}
