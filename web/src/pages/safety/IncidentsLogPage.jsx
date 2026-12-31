import React, { useCallback, useEffect, useState } from 'react';
import { fetchSafetyIncidents } from '../../api/safetyApi';
import { createSafetyRiskZone, fetchSafetyRiskZones } from '../../api/tripApi';
import IncidentDrawer from '../../components/IncidentDrawer';
import StatusBadge from '../../components/StatusBadge';
import { emitToast } from '../../components/ToastHost';

const PRESET_SOHRA_POLYGON = [
  { lat: 25.295, lng: 91.71 },
  { lat: 25.295, lng: 91.745 },
  { lat: 25.325, lng: 91.745 },
  { lat: 25.325, lng: 91.71 },
];

const CRITICAL_TYPES = new Set(['SOS_POLICE', 'SOS_AMBULANCE', 'SILENT_DISTRESS', 'PIN_LOCKOUT_ALERT']);

export default function IncidentsLogPage() {
  const [filterMode, setFilterMode] = useState('ACTIVE');
  const [incidents, setIncidents] = useState([]);
  const [zones, setZones] = useState([]);
  const [selectedId, setSelectedId] = useState(null);
  const [zoneName, setZoneName] = useState('Sohra Heavy Fog Cliff Zone');
  const [zoneSeverity, setZoneSeverity] = useState('HIGH');
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');

  const loadAll = useCallback(async () => {
    setError('');
    try {
      const csv =
        filterMode === 'ALL'
          ? 'OPEN,CALLING,DISPATCHED,RESOLVED,FALSE_ALARM'
          : 'OPEN,CALLING,DISPATCHED';
      const [incRows, zoneRows] = await Promise.all([
        fetchSafetyIncidents(csv),
        fetchSafetyRiskZones().catch(() => []),
      ]);
      setIncidents(Array.isArray(incRows) ? incRows : []);
      setZones(Array.isArray(zoneRows) ? zoneRows : []);
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'Failed to load incidents');
    }
  }, [filterMode]);

  useEffect(() => {
    loadAll();
  }, [loadAll]);

  const handleCreateZone = async (e) => {
    e.preventDefault();
    setError('');
    setMessage('');
    try {
      const created = await createSafetyRiskZone({
        name: zoneName.trim(),
        severity: zoneSeverity,
        boundary: PRESET_SOHRA_POLYGON,
      });
      const msg = `Published active PostGIS risk geofence: ${created.name} (${created.severity}).`;
      setMessage(msg);
      emitToast(msg);
      await loadAll();
    } catch (err) {
      const errMsg = err?.response?.data?.message || err?.message || 'Could not publish risk zone';
      setError(errMsg);
      emitToast(errMsg, 'danger');
    }
  };

  const criticalCount = incidents.filter((i) => CRITICAL_TYPES.has(i.type)).length;

  return (
    <div className="page-shell">
      <div className="workspace-hero">
        <div>
          <div className="eyebrow">STATE TOURIST POLICE · APPEND-ONLY INCIDENT REGISTER &amp; GEOFENCES</div>
          <h2 style={{ margin: 0 }}>Safety Incidents Register &amp; PostGIS Hazard Zones</h2>
          <div style={{ color: 'var(--muted)', fontSize: '0.88rem', marginTop: '0.2rem' }}>
            Inspect any case row to perform Officer Dual-PIN verification (`P12`), audit immutable `incident_events` (`P14`), or publish a live SRID 4326 hazard geofence.
          </div>
        </div>
        <div className="pill-tabs" style={{ marginBottom: 0 }}>
          <button
            type="button"
            className={filterMode === 'ACTIVE' ? 'pill-tab active' : 'pill-tab'}
            onClick={() => setFilterMode('ACTIVE')}
          >
            Active Queue
          </button>
          <button
            type="button"
            className={filterMode === 'ALL' ? 'pill-tab active' : 'pill-tab'}
            onClick={() => setFilterMode('ALL')}
          >
            Full History
          </button>
        </div>
      </div>

      <div className="kpi-strip">
        <div className="kpi-card">
          <div className="kpi-label">Cases in {filterMode === 'ACTIVE' ? 'Active Queue' : 'History'}</div>
          <div className="kpi-value">{incidents.length}</div>
        </div>
        <div className="kpi-card">
          <div className="kpi-label">Critical SOS / Silent Coercion</div>
          <div className="kpi-value" style={{ color: criticalCount > 0 ? 'var(--danger)' : 'var(--ok)' }}>
            {criticalCount}
          </div>
        </div>
        <div className="kpi-card">
          <div className="kpi-label">Active PostGIS Hazard Polygons</div>
          <div className="kpi-value" style={{ color: 'var(--warn)' }}>{zones.length}</div>
        </div>
      </div>

      {message && <div className="badge badge-ok" style={{ padding: '0.55rem 0.85rem', marginBottom: '1rem' }}>{message}</div>}
      {error && <div className="badge badge-danger" style={{ padding: '0.55rem 0.85rem', marginBottom: '1rem' }}>{error}</div>}

      <div className="card">
        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th>Timestamp</th>
                <th>Incident Type</th>
                <th>Severity</th>
                <th>Case Status</th>
                <th>Tourist Identity</th>
                <th>Driver Contact</th>
                <th>Trigger Summary</th>
                <th>Dossier</th>
              </tr>
            </thead>
            <tbody>
              {incidents.map((inc) => (
                <tr key={inc.incidentId}>
                  <td className="mono">{inc.createdAt ? new Date(inc.createdAt).toLocaleTimeString() : '—'}</td>
                  <td><StatusBadge status={inc.type} /></td>
                  <td className="mono">{inc.severity}</td>
                  <td><StatusBadge status={inc.status} /></td>
                  <td>{inc.touristName || '—'} (<code>{inc.touristCode || '—'}</code>)</td>
                  <td className="mono">{inc.driverPhone || '—'}</td>
                  <td>{inc.summaryNote || '—'}</td>
                  <td>
                    <button
                      type="button"
                      className="btn btn-outline"
                      style={{ padding: '0.28rem 0.6rem', fontSize: '0.78rem' }}
                      onClick={() => setSelectedId(inc.incidentId)}
                    >
                      Open Dossier
                    </button>
                  </td>
                </tr>
              ))}
              {incidents.length === 0 && (
                <tr>
                  <td colSpan={8} style={{ textAlign: 'center', color: 'var(--muted)' }}>
                    No incidents matching current filter.
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      </div>

      <IncidentDrawer
        incidentId={selectedId}
        onClose={() => setSelectedId(null)}
        onUpdated={loadAll}
      />

      <div className="grid-2" style={{ marginTop: '1.25rem' }}>
        <div className="card">
          <div className="eyebrow">ACTIVE CORRIDOR POLYGONS</div>
          <h3 style={{ marginTop: 0 }}>Active PostGIS Risk Zones ({zones.length})</h3>
          <div style={{ display: 'grid', gap: '0.6rem' }}>
            {zones.map((z) => (
              <div
                key={z.id}
                style={{
                  padding: '0.8rem',
                  borderRadius: '0.6rem',
                  border: '1px solid var(--border)',
                  background: 'var(--surface-alt)',
                  display: 'flex',
                  justifyContent: 'space-between',
                  alignItems: 'center',
                }}
              >
                <div>
                  <div style={{ fontWeight: 700 }}>{z.name}</div>
                  <div className="mono" style={{ fontSize: '0.76rem', color: 'var(--muted)' }}>
                    {z.boundary?.length || 0}-vertex SRID 4326 polygon
                  </div>
                </div>
                <StatusBadge status={z.severity === 'HIGH' ? 'RISK_ZONE' : 'ACTIVE'} label={z.severity} />
              </div>
            ))}
          </div>
        </div>

        <div className="card">
          <div className="eyebrow">BROADCAST GEOFENCE</div>
          <h3 style={{ marginTop: 0 }}>Publish New Hazard Geofence Polygon</h3>
          <form onSubmit={handleCreateZone} style={{ display: 'grid', gap: '0.85rem' }}>
            <div>
              <label className="label">Hazard Zone Name</label>
              <input className="input" value={zoneName} onChange={(e) => setZoneName(e.target.value)} required />
            </div>
            <div>
              <label className="label">Advisory Severity</label>
              <select className="select" value={zoneSeverity} onChange={(e) => setZoneSeverity(e.target.value)}>
                <option value="HIGH">HIGH (Landslide / Flash Flood)</option>
                <option value="MEDIUM">MEDIUM (Dense Fog / Night Advisory)</option>
                <option value="LOW">LOW (Caution Corridor)</option>
              </select>
            </div>
            <button type="submit" className="btn">
              Publish Sohra Corridor Geofence
            </button>
          </form>
        </div>
      </div>
    </div>
  );
}
