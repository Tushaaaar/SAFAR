import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  fetchRecentVerifications,
  requestBikeOtpChallenge,
  SEED_VERIFIED_QR,
  verifyBikeOtpChallenge,
  verifyTouristPayload,
} from '../../api/operatorApi';
import StatusBadge from '../../components/StatusBadge';

export default function VerifyTouristPage() {
  const [qrOrCode, setQrOrCode] = useState(SEED_VERIFIED_QR);
  const [actionType, setActionType] = useState('HOTEL_CHECKIN');
  const [result, setResult] = useState(null);
  const [history, setHistory] = useState([]);
  const [otpChallenge, setOtpChallenge] = useState(null);
  const [otpCode, setOtpCode] = useState('');
  const [otpResult, setOtpResult] = useState(null);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const [otpLoading, setOtpLoading] = useState(false);

  const loadHistory = useCallback(async () => {
    try {
      const rows = await fetchRecentVerifications();
      setHistory(Array.isArray(rows) ? rows : []);
    } catch {
      // Non-fatal on initial load
    }
  }, []);

  useEffect(() => {
    loadHistory();
  }, [loadHistory]);

  const handleVerify = async (e) => {
    e.preventDefault();
    setError('');
    setOtpChallenge(null);
    setOtpResult(null);
    setLoading(true);
    try {
      const data = await verifyTouristPayload({ qrOrCode, actionType });
      setResult(data);
      await loadHistory();
    } catch (err) {
      setResult(null);
      setError(err?.response?.data?.message || err?.message || 'Verification failed');
    } finally {
      setLoading(false);
    }
  };

  const handleRequestOtp = async () => {
    if (!result?.touristCode) return;
    setError('');
    setOtpResult(null);
    setOtpLoading(true);
    try {
      const ch = await requestBikeOtpChallenge({
        touristCode: result.touristCode,
        purpose: 'BIKE_RENTAL',
      });
      setOtpChallenge(ch);
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'Failed to create 6-digit OTP challenge');
    } finally {
      setOtpLoading(false);
    }
  };

  const handleVerifyOtp = async (e) => {
    e.preventDefault();
    if (!otpChallenge?.challengeId) return;
    setError('');
    setOtpLoading(true);
    try {
      const res = await verifyBikeOtpChallenge({
        challengeId: otpChallenge.challengeId,
        otpCode: otpCode.trim(),
      });
      setOtpResult(res);
      await loadHistory();
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'OTP verification failed');
    } finally {
      setOtpLoading(false);
    }
  };

  return (
    <div className="page-shell">
      <div className="grid-2">
        <div className="card">
          <h2 style={{ marginTop: 0 }}>Zero-PII Tourist Verification</h2>
          <p style={{ color: 'var(--muted)', fontSize: '0.9rem' }}>
            Scan signed SAFAR QR or enter Tourist Code. Raw Aadhaar, Passport, and phone numbers are never exposed (`SEC-1` / `P2`).
          </p>

          <form onSubmit={handleVerify} style={{ display: 'grid', gap: '0.95rem' }}>
            <div>
              <label className="label" htmlFor="action-select">Verification Purpose &amp; Escrow Rule</label>
              <select
                id="action-select"
                className="select"
                value={actionType}
                onChange={(e) => setActionType(e.target.value)}
              >
                <option value="HOTEL_CHECKIN">Hotel / Homestay Check-In (Releases Escrow P8)</option>
                <option value="CAB_BOARDING">Cab Boarding</option>
                <option value="BIKE_RENTAL">Bike Rental (Requires 6-Digit OTP for Payout P4)</option>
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
                Load Seed QR (Emily Watson)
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
              Submit a signed QR payload or Tourist Code to inspect the masked response and trigger check-in or Bike OTP release.
            </p>
          ) : (
            <div style={{ display: 'grid', gap: '0.8rem' }}>
              <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
                <StatusBadge status={result.valid ? 'VALID' : 'INVALID'} label={result.valid ? 'VERIFIED GREEN' : 'REJECTED'} />
                <StatusBadge status={result.status} />
              </div>

              <div style={{ background: 'var(--surface-alt)', padding: '0.9rem', borderRadius: '0.6rem', display: 'grid', gap: '0.42rem', fontSize: '0.9rem' }}>
                <div><strong>Tourist Code:</strong> <code>{result.touristCode || '—'}</code></div>
                <div><strong>Full Name:</strong> {result.fullName || '—'}</div>
                <div><strong>Method:</strong> <code>{result.verificationMethod}</code></div>
                <div><strong>Reason:</strong> {result.reason}</div>
                <div><strong>Expires At:</strong> {result.expiresAt ? new Date(result.expiresAt).toUTCString() : '—'}</div>
                <div><strong>Government ID / Phone:</strong> <span style={{ color: 'var(--ok)', fontWeight: 700 }}>Hidden (Zero-PII Enforced)</span></div>
              </div>

              {result.valid && actionType === 'HOTEL_CHECKIN' && (
                <div className="badge badge-ok" style={{ padding: '0.5rem 0.75rem' }}>
                  Homestay/Tour Check-In Recorded — Active booking escrow auto-released (`RELEASED`).
                </div>
              )}

              {result.valid && result.touristCode && (
                <div style={{ display: 'flex', gap: '0.55rem', flexWrap: 'wrap' }}>
                  <Link className="btn btn-outline" to={`/operator/form3/${encodeURIComponent(result.touristCode)}`}>
                    Open Foreign Guest Form III
                  </Link>
                  <button type="button" className="btn" onClick={handleRequestOtp} disabled={otpLoading}>
                    {otpLoading ? 'Sending OTP...' : 'Send 6-Digit Bike Rental OTP'}
                  </button>
                </div>
              )}

              {otpChallenge && (
                <form
                  onSubmit={handleVerifyOtp}
                  style={{ borderTop: '1px solid var(--border)', paddingTop: '0.8rem', display: 'grid', gap: '0.6rem' }}
                >
                  <div style={{ fontSize: '0.84rem', color: 'var(--muted)' }}>
                    6-digit OTP issued to <strong>{otpChallenge.touristCode}</strong> (visible on Tourist&rsquo;s Explore → Digital ID tab; expires {new Date(otpChallenge.expiresAt).toLocaleTimeString()}).
                  </div>
                  <div style={{ display: 'flex', gap: '0.5rem' }}>
                    <input
                      className="input"
                      maxLength={6}
                      pattern="\d{6}"
                      placeholder="Enter 6-digit OTP"
                      value={otpCode}
                      onChange={(e) => setOtpCode(e.target.value)}
                      required
                    />
                    <button type="submit" className="btn" disabled={otpLoading}>
                      Verify OTP &amp; Release Escrow
                    </button>
                  </div>
                </form>
              )}

              {otpResult && (
                <div className={otpResult.verified ? 'badge badge-ok' : 'badge badge-danger'} style={{ padding: '0.55rem 0.75rem' }}>
                  {otpResult.verified
                    ? '6-Digit Dual-Factor OTP Verified — Bike Rental Checked In & Operator Escrow Released!'
                    : `OTP Invalid (${otpResult.remainingAttempts} attempts left)`}
                </div>
              )}
            </div>
          )}
        </div>
      </div>

      <div className="card" style={{ marginTop: '1.25rem' }}>
        <h3 style={{ marginTop: 0 }}>Recent Operator Verification Audit Trail</h3>
        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th>Time</th>
                <th>Scanned Code</th>
                <th>Purpose</th>
                <th>Method</th>
                <th>Result</th>
                <th>OTP Verified</th>
              </tr>
            </thead>
            <tbody>
              {history.map((row) => (
                <tr key={row.id}>
                  <td>{row.verifiedAt ? new Date(row.verifiedAt).toLocaleTimeString() : '—'}</td>
                  <td><code>{row.scannedCode || '—'}</code></td>
                  <td>{row.actionType}</td>
                  <td><code>{row.verificationMethod}</code></td>
                  <td>
                    <StatusBadge
                      status={row.resultValid ? 'VALID' : 'INVALID'}
                      label={row.resultValid ? 'VALID' : row.failureReason || 'REJECTED'}
                    />
                  </td>
                  <td>{row.otpVerified ? 'Yes (6-Digit)' : 'No'}</td>
                </tr>
              ))}
              {history.length === 0 && (
                <tr>
                  <td colSpan={6} style={{ textAlign: 'center', color: 'var(--muted)' }}>
                    No scans recorded by this operator yet.
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
