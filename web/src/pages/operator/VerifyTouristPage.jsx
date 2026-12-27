import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { SEED_VERIFIED_QR, verifyTouristPayload } from '../../api/operatorApi';
import StatusBadge from '../../components/StatusBadge';

export default function VerifyTouristPage() {
  const [qrOrCode, setQrOrCode] = useState(SEED_VERIFIED_QR);
  const [actionType, setActionType] = useState('HOTEL_CHECKIN');
  const [result, setResult] = useState(null);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  const handleVerify = async (e) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      const data = await verifyTouristPayload({ qrOrCode, actionType });
      setResult(data);
    } catch (err) {
      setResult(null);
      setError(err?.response?.data?.message || err?.message || 'Verification failed');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="page-shell">
      <div className="grid-2">
        <div className="card">
          <h2 style={{ marginTop: 0 }}>Zero-PII Tourist Verification</h2>
          <p style={{ color: 'var(--muted)', fontSize: '0.9rem' }}>
            Scan signed SAFAR QR or enter Tourist Code. Raw Aadhaar, Passport, and phone numbers are never exposed (`SEC-1`).
          </p>

          <form onSubmit={handleVerify} style={{ display: 'grid', gap: '0.95rem' }}>
            <div>
              <label className="label" htmlFor="action-select">Verification Purpose</label>
              <select
                id="action-select"
                className="select"
                value={actionType}
                onChange={(e) => setActionType(e.target.value)}
              >
                <option value="HOTEL_CHECKIN">Hotel / Homestay Check-In</option>
                <option value="CAB_BOARDING">Cab Boarding</option>
                <option value="BIKE_RENTAL">Bike Rental (OTP Required for Payout)</option>
                <option value="GENERAL_VERIFY">General Verification</option>
              </select>
            </div>

            <div>
              <label className="label" htmlFor="qr-input">Signed QR Payload or Tourist Code</label>
              <input
                id="qr-input"
                className="input"
                value={qrOrCode}
                onChange={(e) => setQrOrCode(e.target.value)}
                placeholder="SAFAR-2026-0001.<epoch>.<hmac> or SAFAR-2026-0001"
                required
              />
            </div>

            <div style={{ display: 'flex', gap: '0.6rem', flexWrap: 'wrap' }}>
              <button type="submit" className="btn" disabled={loading}>
                {loading ? 'Verifying...' : 'Verify Tourist ID'}
              </button>
              <button
                type="button"
                className="btn btn-outline"
                onClick={() => setQrOrCode(SEED_VERIFIED_QR)}
              >
                Load Verified Seed QR
              </button>
            </div>
          </form>

          {error && (
            <div className="badge badge-danger" style={{ marginTop: '1rem', padding: '0.55rem 0.8rem' }}>
              {error}
            </div>
          )}
        </div>

        <div className="card">
          <h3 style={{ marginTop: 0 }}>Masked Verification Response (8-Field Zero-PII Contract)</h3>
          {!result ? (
            <p style={{ color: 'var(--muted)' }}>
              Submit a signed QR payload or Tourist Code to inspect the masked response.
            </p>
          ) : (
            <div style={{ display: 'grid', gap: '0.75rem' }}>
              <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
                <StatusBadge status={result.valid ? 'VALID' : 'INVALID'} label={result.valid ? 'VERIFIED GREEN' : 'REJECTED'} />
                <StatusBadge status={result.status} />
              </div>

              <div style={{ background: 'var(--surface-alt)', padding: '0.9rem', borderRadius: '0.6rem', display: 'grid', gap: '0.45rem', fontSize: '0.92rem' }}>
                <div><strong>Tourist Code:</strong> {result.touristCode || '—'}</div>
                <div><strong>Full Name:</strong> {result.fullName || '—'}</div>
                <div><strong>Method:</strong> <code>{result.verificationMethod}</code></div>
                <div><strong>Reason:</strong> {result.reason}</div>
                <div><strong>Expires At:</strong> {result.expiresAt ? new Date(result.expiresAt).toUTCString() : '—'}</div>
                <div><strong>Government ID / Phone:</strong> <span style={{ color: 'var(--ok)', fontWeight: 600 }}>Hidden (Zero-PII Enforced)</span></div>
              </div>

              {result.valid && result.touristCode && (
                <div>
                  <Link className="btn btn-outline" to={`/operator/form3/${encodeURIComponent(result.touristCode)}`}>
                    Open Foreign Guest Form III Preview
                  </Link>
                </div>
              )}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
