import React, { useCallback, useEffect, useState } from 'react';
import {
  fetchSafetyIncidentDetail,
  updateSafetyIncident,
  verifyIncidentPinByOfficer,
} from '../api/safetyApi';
import StatusBadge from './StatusBadge';

export default function IncidentDrawer({ incidentId, onClose, onUpdated }) {
  const [detail, setDetail] = useState(null);
  const [pinInput, setPinInput] = useState('');
  const [pinOutcome, setPinOutcome] = useState(null);
  const [assignedUnit, setAssignedUnit] = useState('PCR-Shillong-01');
  const [statusTarget, setStatusTarget] = useState('DISPATCHED');
  const [note, setNote] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  const loadDetail = useCallback(async () => {
    if (!incidentId) return;
    setError('');
    try {
      const d = await fetchSafetyIncidentDetail(incidentId);
      setDetail(d);
      if (d?.assignedUnit) setAssignedUnit(d.assignedUnit);
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'Could not load incident details');
    }
  }, [incidentId]);

  useEffect(() => {
    setPinOutcome(null);
    setPinInput('');
    loadDetail();
  }, [loadDetail]);

  if (!incidentId) return null;

  const handleVerifyPin = async (e) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      const res = await verifyIncidentPinByOfficer(incidentId, pinInput.trim());
      setPinOutcome(res);
      setPinInput('');
      await loadDetail();
      onUpdated?.();
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'Invalid PIN attempt');
      await loadDetail();
      onUpdated?.();
    } finally {
      setLoading(false);
    }
  };

  const handleStatusUpdate = async (e) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      const updated = await updateSafetyIncident(incidentId, {
        status: statusTarget,
        assignedUnit: assignedUnit.trim() || null,
        note: note.trim() || null,
      });
      setDetail(updated);
      setNote('');
      onUpdated?.();
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'Status update failed');
    } finally {
      setLoading(false);
    }
  };

  const activeCoercionWarning =
    pinOutcome?.coercionScriptWarning ||
    (detail?.type === 'SILENT_DISTRESS'
      ? "COERCION ALERT — Speak calmly, tell caller 'Thank you, alert closed', hang up normally, and dispatch Police silently."
      : null);

  return (
    <div className="card" style={{ border: '2px solid var(--brand)', marginTop: '1rem' }}>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '0.75rem', flexWrap: 'wrap', marginBottom: '0.85rem' }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem', flexWrap: 'wrap' }}>
          <h3 style={{ margin: 0 }}>Police Command Incident Drawer</h3>
          {detail && <StatusBadge status={detail.type} />}
          {detail && <StatusBadge status={detail.status} />}
        </div>
        <button type="button" className="btn btn-outline" onClick={onClose}>
          Close Drawer
        </button>
      </div>

      {activeCoercionWarning && (
        <div className="coercion-banner" style={{ marginBottom: '1rem' }}>
          🚨 {activeCoercionWarning}
        </div>
      )}

      {error && (
        <div className="badge badge-danger" style={{ padding: '0.55rem 0.8rem', marginBottom: '0.85rem' }}>
          {error}
        </div>
      )}

      {!detail ? (
        <p style={{ color: 'var(--muted)' }}>Loading incident dossier...</p>
      ) : (
        <div className="grid-2">
          <div style={{ display: 'grid', gap: '0.75rem' }}>
            <div style={{ background: 'var(--surface-alt)', padding: '0.9rem', borderRadius: '0.6rem', display: 'grid', gap: '0.35rem', fontSize: '0.88rem' }}>
              <div><strong>Tourist:</strong> {detail.touristName || '—'} (<code>{detail.touristCode || '—'}</code>)</div>
              <div><strong>Emergency Phone (Police Authorized):</strong> {detail.touristPhone || '—'}</div>
              <div><strong>Next-of-Kin Contact:</strong> {detail.emergencyContact || '—'}</div>
              {detail.driverPhone && <div><strong>Assigned Cab Driver Phone:</strong> {detail.driverPhone}</div>}
              <div>
                <strong>Coordinates:</strong>{' '}
                {typeof detail.lat === 'number' && typeof detail.lng === 'number'
                  ? `${detail.lat.toFixed(5)}, ${detail.lng.toFixed(5)}`
                  : '—'}
              </div>
              <div><strong>Summary:</strong> {detail.summaryNote || '—'}</div>
              <div><strong>Assigned Unit:</strong> {detail.assignedUnit || 'Unassigned'}</div>
            </div>

            <form onSubmit={handleVerifyPin} style={{ border: '1px solid var(--border)', padding: '0.85rem', borderRadius: '0.6rem', display: 'grid', gap: '0.55rem' }}>
              <div style={{ fontWeight: 700, fontSize: '0.9rem' }}>
                Officer Voice Call Dual-PIN Verification (`SEC-4` / `P12`)
              </div>
              <div style={{ fontSize: '0.8rem', color: 'var(--muted)' }}>
                Attempts used: {detail.pinAttempts}/3 · {detail.pinLocked ? 'LOCKED (Escrow Frozen)' : 'Enter spoken PIN (e.g. Safe 1234 vs Coerced 9999)'}
              </div>
              <div style={{ display: 'flex', gap: '0.5rem' }}>
                <input
                  type="password"
                  className="input"
                  placeholder="Enter spoken 4-6 digit PIN"
                  value={pinInput}
                  onChange={(e) => setPinInput(e.target.value)}
                  disabled={detail.pinLocked || loading}
                  required
                />
                <button type="submit" className="btn" disabled={detail.pinLocked || loading}>
                  Verify PIN
                </button>
              </div>
            </form>

            <form onSubmit={handleStatusUpdate} style={{ border: '1px solid var(--border)', padding: '0.85rem', borderRadius: '0.6rem', display: 'grid', gap: '0.6rem' }}>
              <div style={{ fontWeight: 700, fontSize: '0.9rem' }}>Dispatch &amp; Case Status Transition</div>
              <div className="grid-2" style={{ gap: '0.6rem' }}>
                <select className="select" value={statusTarget} onChange={(e) => setStatusTarget(e.target.value)}>
                  <option value="CALLING">CALLING (Voice Check)</option>
                  <option value="DISPATCHED">DISPATCHED (Patrol En Route)</option>
                  <option value="RESOLVED">RESOLVED</option>
                  <option value="FALSE_ALARM">FALSE_ALARM</option>
                </select>
                <input
                  className="input"
                  placeholder="Assigned Patrol Unit"
                  value={assignedUnit}
                  onChange={(e) => setAssignedUnit(e.target.value)}
                />
              </div>
              <input
                className="input"
                placeholder="Command audit note..."
                value={note}
                onChange={(e) => setNote(e.target.value)}
              />
              <button type="submit" className="btn btn-outline" disabled={loading}>
                Commit Status &amp; Append Audit Event
              </button>
            </form>
          </div>

          <div style={{ display: 'flex', flexDirection: 'column', gap: '0.55rem' }}>
            <div style={{ fontWeight: 700, fontSize: '0.92rem' }}>
              Immutable Append-Only Event Timeline (`incident_events` Trigger `P14`)
            </div>
            <div style={{ maxHeight: 360, overflowY: 'auto', display: 'grid', gap: '0.5rem' }}>
              {(detail.events || []).map((ev) => (
                <div
                  key={ev.id}
                  style={{
                    background: 'var(--surface-alt)',
                    border: '1px solid var(--border)',
                    borderRadius: '0.5rem',
                    padding: '0.6rem 0.75rem',
                    fontSize: '0.83rem',
                  }}
                >
                  <div style={{ display: 'flex', justifyContent: 'space-between', fontWeight: 700 }}>
                    <code>{ev.eventType}</code>
                    <span style={{ color: 'var(--muted)', fontWeight: 400 }}>
                      {ev.createdAt ? new Date(ev.createdAt).toLocaleTimeString() : ''}
                    </span>
                  </div>
                  {ev.notes && <div style={{ marginTop: '0.2rem', color: 'var(--text)' }}>{ev.notes}</div>}
                </div>
              ))}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
