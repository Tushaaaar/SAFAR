import React, { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { fetchForm3 } from '../../api/operatorApi';
import StatusBadge from '../../components/StatusBadge';

export default function Form3Page() {
  const { code } = useParams();
  const [form3, setForm3] = useState(null);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError('');
    fetchForm3(code)
      .then((data) => {
        if (active) setForm3(data);
      })
      .catch((err) => {
        if (active) {
          setError(err?.response?.data?.message || err?.message || 'Unable to generate Form III');
        }
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [code]);

  return (
    <div className="page-shell" style={{ maxWidth: 860 }}>
      <div className="no-print" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '1rem', flexWrap: 'wrap', gap: '0.6rem' }}>
        <Link to="/operator/verify" className="btn btn-outline">
          ← Back to Zero-PII Verification
        </Link>
        {form3 && (
          <button type="button" className="btn" onClick={() => window.print()}>
            Print / Save Form III PDF
          </button>
        )}
      </div>

      {loading && <div className="card">Generating Statutory Form III...</div>}

      {error && (
        <div className="card">
          <div className="badge badge-danger" style={{ padding: '0.6rem 0.85rem' }}>{error}</div>
        </div>
      )}

      {form3 && (
        <div className="card print-sheet">
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', borderBottom: '2px solid var(--text)', paddingBottom: '0.9rem', marginBottom: '1.1rem', flexWrap: 'wrap', gap: '0.75rem' }}>
            <div>
              <div style={{ fontSize: '0.78rem', fontWeight: 700, color: 'var(--muted)' }}>
                REGISTRATION OF FOREIGNERS RULES · MEGHALAYA TOURISM SAFETY CORRIDOR
              </div>
              <h2 style={{ margin: '0.25rem 0 0' }}>Statutory Hotel Register — Form III (C-Form Readiness)</h2>
            </div>
            <StatusBadge
              status={form3.withinStatutoryWindow ? 'VALID' : 'EXPIRED'}
              label={form3.withinStatutoryWindow ? 'WITHIN 24H STATUTORY WINDOW' : 'PAST 24H WINDOW'}
            />
          </div>

          <div className="grid-2" style={{ marginBottom: '1rem' }}>
            <div style={{ background: 'var(--surface-alt)', padding: '0.9rem', borderRadius: '0.55rem', display: 'grid', gap: '0.4rem', fontSize: '0.9rem' }}>
              <div style={{ fontWeight: 700, color: 'var(--brand)' }}>Accommodation Operator</div>
              <div><strong>Establishment:</strong> {form3.hotelName}</div>
              <div><strong>City / District:</strong> {form3.hotelCity}</div>
              <div><strong>GSTIN:</strong> <code>{form3.hotelGstin || '—'}</code></div>
              <div><strong>Audit Reference:</strong> <code>{form3.verificationAuditRef}</code></div>
            </div>

            <div style={{ background: 'var(--surface-alt)', padding: '0.9rem', borderRadius: '0.55rem', display: 'grid', gap: '0.4rem', fontSize: '0.9rem' }}>
              <div style={{ fontWeight: 700, color: 'var(--brand)' }}>Verified Guest Identity (Zero-PII Shielded)</div>
              <div><strong>SAFAR Tourist Code:</strong> <code>{form3.touristCode}</code></div>
              <div><strong>Full Name:</strong> {form3.fullName}</div>
              <div><strong>Nationality:</strong> {form3.nationality} ({form3.foreignNational ? 'Foreign National' : 'Domestic Guest'})</div>
              <div><strong>Booth-Verified Document:</strong> {form3.verifiedDocType} (Encrypted at FRRO/Tourism Vault)</div>
            </div>
          </div>

          <div style={{ border: '1px solid var(--border)', borderRadius: '0.55rem', padding: '0.9rem', display: 'grid', gap: '0.45rem', fontSize: '0.88rem' }}>
            <div><strong>Check-In Timestamp (UTC):</strong> {form3.checkedInAt ? new Date(form3.checkedInAt).toUTCString() : '—'}</div>
            <div><strong>24-Hour FRRO Filing Deadline:</strong> {form3.reportDeadline ? new Date(form3.reportDeadline).toUTCString() : '—'}</div>
            <div style={{ color: 'var(--ok)', fontWeight: 600 }}>
              Zero-PII Compliance Note: Raw passport number is cryptographically bound to {form3.touristCode} at the Government Tourism Booth without exposing photocopy PII at hotel reception desks.
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
