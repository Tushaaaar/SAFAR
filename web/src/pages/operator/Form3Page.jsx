import React, { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { fetchForm3 } from '../../api/operatorApi';
import { useAuth } from '../../auth/AuthContext';
import StatusBadge from '../../components/StatusBadge';

export default function Form3Page() {
  const { code } = useParams();
  const { workspace } = useAuth();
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
    <div className="page-shell" style={{ maxWidth: 940 }}>
      <div className="workspace-hero no-print">
        <div>
          <div className="eyebrow">STATUTORY ACCOMMODATION REGISTER · FRRO C-FORM READINESS</div>
          <h2 style={{ margin: 0 }}>Form III Guest Arrival Extract ({code})</h2>
          <div style={{ color: 'var(--muted)', fontSize: '0.88rem', marginTop: '0.2rem' }}>
            {workspace?.organization
              ? `${workspace.organization.orgName} · ${workspace.organization.city}`
              : 'Verified Homestay Reception Desk'}{' '}
            — Zero-PII compliant statutory hotel register extract without raw passport photocopies.
          </div>
        </div>
        <div style={{ display: 'flex', gap: '0.55rem', flexWrap: 'wrap' }}>
          <Link to="/operator/verify" className="btn btn-outline">
            ← Back to Check-In Desk
          </Link>
          {form3 && (
            <button type="button" className="btn" onClick={() => window.print()}>
              Print / Save Form III PDF
            </button>
          )}
        </div>
      </div>

      {loading && <div className="card">Generating Statutory Form III...</div>}

      {error && (
        <div className="card">
          <div className="badge badge-danger" style={{ padding: '0.6rem 0.85rem' }}>{error}</div>
        </div>
      )}

      {form3 && (
        <div className="card print-sheet">
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', borderBottom: '2px solid var(--text)', paddingBottom: '0.95rem', marginBottom: '1.15rem', flexWrap: 'wrap', gap: '0.75rem' }}>
            <div>
              <div className="mono" style={{ fontSize: '0.74rem', fontWeight: 700, color: 'var(--muted)', letterSpacing: '0.06em' }}>
                REGISTRATION OF FOREIGNERS RULES · MEGHALAYA TOURISM SAFETY CORRIDOR
              </div>
              <h2 style={{ margin: '0.25rem 0 0' }}>Statutory Hotel Register — Form III (C-Form Extract)</h2>
            </div>
            <StatusBadge
              status={form3.withinStatutoryWindow ? 'VALID' : 'EXPIRED'}
              label={form3.withinStatutoryWindow ? 'WITHIN 24H STATUTORY WINDOW' : 'PAST 24H WINDOW'}
            />
          </div>

          <div className="grid-2" style={{ marginBottom: '1rem' }}>
            <div style={{ background: 'var(--surface-alt)', border: '1px solid var(--border)', padding: '1rem', borderRadius: '0.65rem', display: 'grid', gap: '0.45rem', fontSize: '0.9rem' }}>
              <div className="eyebrow" style={{ marginBottom: '0.1rem' }}>1. Registered Accommodation Operator</div>
              <div><strong>Establishment:</strong> {form3.hotelName}</div>
              <div><strong>City / District:</strong> {form3.hotelCity}</div>
              <div><strong>Registered GSTIN:</strong> <code>{form3.hotelGstin || '—'}</code></div>
              <div><strong>Check-In Audit Ref:</strong> <code>{form3.verificationAuditRef}</code></div>
            </div>

            <div style={{ background: 'var(--surface-alt)', border: '1px solid var(--border)', padding: '1rem', borderRadius: '0.65rem', display: 'grid', gap: '0.45rem', fontSize: '0.9rem' }}>
              <div className="eyebrow" style={{ marginBottom: '0.1rem' }}>2. Verified Guest Identity (`SEC-1` Zero-PII)</div>
              <div><strong>SAFAR Visitor Pass:</strong> <code>{form3.touristCode}</code></div>
              <div><strong>Verified Full Name:</strong> <strong>{form3.fullName}</strong></div>
              <div><strong>Nationality Tier:</strong> {form3.nationality} ({form3.foreignNational ? 'Foreign National' : 'Domestic Guest'})</div>
              <div><strong>Booth-Verified KYC Vault:</strong> <code>{form3.verifiedDocType}</code> (AES-256-GCM Encrypted)</div>
            </div>
          </div>

          <div style={{ border: '1px solid var(--border)', borderRadius: '0.65rem', padding: '1rem', display: 'grid', gap: '0.5rem', fontSize: '0.88rem' }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: '0.5rem' }}>
              <div><strong>Verified Check-In Timestamp (UTC):</strong> <span className="mono">{form3.checkedInAt ? new Date(form3.checkedInAt).toUTCString() : '—'}</span></div>
              <div><strong>24-Hour FRRO Filing Deadline:</strong> <span className="mono">{form3.reportDeadline ? new Date(form3.reportDeadline).toUTCString() : '—'}</span></div>
            </div>
            <div style={{ color: 'var(--ok)', fontWeight: 600, borderTop: '1px dashed var(--border)', paddingTop: '0.55rem' }}>
              Zero-PII Statutory Attestation: Raw identity document number is cryptographically bound to {form3.touristCode} at the Government Entry Booth (`AES-256-GCM` + `TouristIdRegistry.sol`), eliminating paper passport photocopying at private reception desks.
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
