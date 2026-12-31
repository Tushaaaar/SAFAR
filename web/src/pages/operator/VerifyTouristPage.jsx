import React, { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  fetchRecentVerifications,
  requestBikeOtpChallenge,
  SEED_VERIFIED_QR,
  verifyBikeOtpChallenge,
  verifyTouristPayload,
} from '../../api/operatorApi';
import { useAuth } from '../../auth/AuthContext';
import QrCameraScanner from '../../components/QrCameraScanner';
import StatusBadge from '../../components/StatusBadge';
import { emitToast } from '../../components/ToastHost';
import { DEMO_MODE } from '../../utils/appMode';

const DESK_CONFIG = {
  HOTEL: {
    actionType: 'HOTEL_CHECKIN',
    eyebrow: 'HOMESTAY & TOUR RECEPTION DESK · ESCROW RULE P8',
    heading: 'Zero-PII Guest Check-In & Statutory Form III Desk',
    sub: 'Scanning a guest’s signed SAFAR QR verifies identity without exposing raw Passport/Aadhaar numbers and immediately releases your Homestay/Tour escrow payout.',
    buttonLabel: 'Verify Guest QR & Complete Check-In',
  },
  CAB: {
    actionType: 'CAB_BOARDING',
    eyebrow: 'CORRIDOR CAB BOARDING CHECK · POSTGIS TELEMETRY',
    heading: 'Passenger Zero-PII Boarding Verification',
    sub: 'Confirm passenger pass validity prior to hill-corridor departure, then launch monitored route assignment with 1 click.',
    buttonLabel: 'Verify Passenger Boarding Pass',
  },
  BIKE: {
    actionType: 'BIKE_RENTAL',
    eyebrow: 'ADVENTURE BIKE DUAL-FACTOR HANDOVER · ESCROW RULE P4',
    heading: '2-Step Anti-Fraud Bike Rental Handover Console',
    sub: 'Step 1 verifies rider identity (escrow stays locked). Step 2 verifies the 6-digit inspection OTP from the rider’s screen to release rental payout.',
    buttonLabel: 'Step 1: Verify Rider QR Pass',
  },
};

export default function VerifyTouristPage() {
  const { persona, workspace } = useAuth();
  const navigate = useNavigate();
  const desk = DESK_CONFIG[persona] || DESK_CONFIG.HOTEL;

  const [qrOrCode, setQrOrCode] = useState(DEMO_MODE ? SEED_VERIFIED_QR : '');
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
      // Non-fatal
    }
  }, []);

  useEffect(() => {
    loadHistory();
  }, [loadHistory]);

  const executeVerify = async (payloadValue) => {
    setError('');
    setOtpChallenge(null);
    setOtpResult(null);
    setLoading(true);
    try {
      const data = await verifyTouristPayload({
        qrOrCode: payloadValue,
        actionType: desk.actionType,
      });
      setResult(data);
      if (data.valid) {
        emitToast(
          persona === 'HOTEL'
            ? `Verified ${data.fullName} — Homestay escrow auto-released!`
            : `Verified ${data.fullName} (${data.touristCode})`
        );
      } else {
        emitToast(`Pass rejected: ${data.reason}`, 'danger');
      }
      await loadHistory();
    } catch (err) {
      setResult(null);
      setError(err?.response?.data?.message || err?.message || 'Verification failed');
    } finally {
      setLoading(false);
    }
  };

  const handleVerifySubmit = (e) => {
    e.preventDefault();
    executeVerify(qrOrCode);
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
      emitToast(`6-digit handover OTP sent to ${ch.touristCode}'s Tourist Pass.`);
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'Failed to issue 6-digit OTP challenge');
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
      if (res.verified) {
        emitToast('6-Digit OTP verified — Bike Rental Escrow RELEASED!');
      }
      await loadHistory();
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'OTP verification failed');
    } finally {
      setOtpLoading(false);
    }
  };

  return (
    <div className="page-shell">
      <div className="workspace-hero">
        <div>
          <div className="eyebrow">{desk.eyebrow}</div>
          <h2 style={{ margin: 0 }}>{desk.heading}</h2>
          <div style={{ color: 'var(--muted)', fontSize: '0.88rem', marginTop: '0.2rem', maxWidth: 820 }}>
            {desk.sub}
          </div>
        </div>
        {workspace?.organization && (
          <div style={{ textAlign: 'right' }}>
            <StatusBadge status="VERIFIED" label={`VERIFIED ${workspace.organization.category}`} />
            <div className="mono" style={{ fontSize: '0.78rem', color: 'var(--muted)', marginTop: '0.25rem' }}>
              {workspace.organization.orgName} · {workspace.organization.city}
            </div>
          </div>
        )}
      </div>

      {/* Bike Persona Dedicated 2-Step Escrow Lock Progress Bar */}
      {persona === 'BIKE' && (
        <div className="stepper-grid" style={{ marginBottom: '1.25rem' }}>
          <div className={!result?.valid ? 'step-card active' : 'step-card'}>
            <div className="mono" style={{ fontSize: '0.73rem', color: 'var(--brand)', fontWeight: 700 }}>
              STEP 1 · RIDER ZERO-PII QR SCAN
            </div>
            <div style={{ fontSize: '0.86rem', marginTop: '0.2rem' }}>
              Confirms active SAFAR pass while keeping rental funds locked (`ESCROW_HELD`).
            </div>
          </div>
          <div className={result?.valid && !otpResult?.verified ? 'step-card active' : 'step-card'}>
            <div className="mono" style={{ fontSize: '0.73rem', color: 'var(--brand)', fontWeight: 700 }}>
              STEP 2 · 6-DIGIT RIDER INSPECTION OTP
            </div>
            <div style={{ fontSize: '0.86rem', marginTop: '0.2rem' }}>
              Rider inspects bike &amp; reads 6-digit OTP from their pass (max 3 attempts).
            </div>
          </div>
          <div className={otpResult?.verified ? 'step-card active' : 'step-card'}>
            <div className="mono" style={{ fontSize: '0.73rem', color: 'var(--ok)', fontWeight: 700 }}>
              STEP 3 · ESCROW PAYOUT UNLOCKED
            </div>
            <div style={{ fontSize: '0.86rem', marginTop: '0.2rem' }}>
              {otpResult?.verified ? 'Payout RELEASED to Shillong Himalayan Bike Rentals!' : 'Unlocks immediately upon valid OTP.'}
            </div>
          </div>
        </div>
      )}

      <div className="grid-2">
        <div className="card" style={{ display: 'grid', gap: '1rem' }}>
          <QrCameraScanner
            onDecoded={(decoded) => {
              setQrOrCode(decoded);
              executeVerify(decoded);
            }}
          />

          <form onSubmit={handleVerifySubmit} style={{ display: 'grid', gap: '0.9rem' }}>
            <div>
              <label className="label">Locked Desk Action</label>
              <input className="input mono" value={desk.actionType} readOnly />
            </div>

            <div>
              <label className="label" htmlFor="qr-input">Signed QR Payload or Visitor Code</label>
              <input
                id="qr-input"
                className="input mono"
                value={qrOrCode}
                onChange={(e) => setQrOrCode(e.target.value)}
                placeholder="SAFAR-2026-0001.<epoch>.<hmac>"
                required
              />
            </div>

            <div style={{ display: 'flex', gap: '0.6rem', flexWrap: 'wrap' }}>
              <button type="submit" className="btn" disabled={loading}>
                {loading ? 'Verifying Signature...' : desk.buttonLabel}
              </button>
              {DEMO_MODE && (
                <button
                  type="button"
                  className="btn btn-outline"
                  onClick={() => setQrOrCode(SEED_VERIFIED_QR)}
                >
                  Load Emily Watson Seed QR
                </button>
              )}
            </div>
          </form>

          {error && (
            <div className="badge badge-danger" style={{ padding: '0.6rem 0.85rem' }}>
              {error}
            </div>
          )}
        </div>

        <div className="card">
          <div className="eyebrow">8-Field Zero-PII Response (`SEC-1`)</div>
          <h3 style={{ marginTop: 0 }}>
            {persona === 'HOTEL' && 'Guest Check-In & Form III Readiness'}
            {persona === 'CAB' && 'Passenger Boarding Clearance'}
            {persona === 'BIKE' && 'Rider Clearance & 6-Digit OTP Handover'}
          </h3>

          {!result ? (
            <p style={{ color: 'var(--muted)' }}>
              Scan via webcam/image or verify the signed QR token on the left to view the masked Zero-PII response.
            </p>
          ) : (
            <div style={{ display: 'grid', gap: '0.85rem' }}>
              <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
                <StatusBadge status={result.valid ? 'VALID' : 'INVALID'} label={result.valid ? 'SIGNATURE & STATUS VALID' : 'REJECTED'} />
                <StatusBadge status={result.status} />
              </div>

              <div style={{ background: 'var(--surface-alt)', padding: '0.95rem', borderRadius: '0.65rem', display: 'grid', gap: '0.45rem', fontSize: '0.9rem' }}>
                <div><strong>Tourist Code:</strong> <code>{result.touristCode || '—'}</code></div>
                <div><strong>Verified Name:</strong> <strong>{result.fullName || '—'}</strong></div>
                <div><strong>Auth Method:</strong> <code>{result.verificationMethod}</code> ({result.reason})</div>
                <div><strong>Pass Expiry:</strong> {result.expiresAt ? new Date(result.expiresAt).toUTCString() : '—'}</div>
                <div>
                  <strong>Passport / Aadhaar / Phone:</strong>{' '}
                  <span style={{ color: 'var(--ok)', fontWeight: 700 }}>Cryptographically Shielded (Zero-PII)</span>
                </div>
              </div>

              {/* Persona-Specific Next Step Surface! */}
              {result.valid && persona === 'HOTEL' && (
                <div style={{ display: 'grid', gap: '0.65rem' }}>
                  <div className="badge badge-ok" style={{ padding: '0.6rem 0.85rem' }}>
                    ✓ Homestay / Tour Check-In Recorded — Active Booking Escrow Auto-Released (`RELEASED`).
                  </div>
                  <div style={{ display: 'flex', gap: '0.6rem', flexWrap: 'wrap' }}>
                    <Link className="btn" to={`/operator/form3/${encodeURIComponent(result.touristCode)}`}>
                      Generate Statutory FRRO Form III →
                    </Link>
                    <Link className="btn btn-outline" to="/operator/payouts">
                      View Released Escrow Payout
                    </Link>
                  </div>
                </div>
              )}

              {result.valid && persona === 'CAB' && (
                <div style={{ display: 'grid', gap: '0.65rem' }}>
                  <div className="badge badge-ok" style={{ padding: '0.6rem 0.85rem' }}>
                    ✓ Passenger Cleared for Corridor Boarding — Assign PostGIS Route to Begin Live Safety Watch.
                  </div>
                  <div>
                    <button
                      type="button"
                      className="btn"
                      onClick={() => navigate(`/operator/trips?touristCode=${encodeURIComponent(result.touristCode)}`)}
                    >
                      Assign Monitored Corridor Route for {result.touristCode} →
                    </button>
                  </div>
                </div>
              )}

              {result.valid && persona === 'BIKE' && (
                <div style={{ display: 'grid', gap: '0.7rem', borderTop: '1px solid var(--border)', paddingTop: '0.8rem' }}>
                  <div className="badge badge-warn" style={{ padding: '0.55rem 0.8rem' }}>
                    Escrow remains ESCROW_HELD until rider confirms 6-digit inspection OTP below.
                  </div>

                  {!otpChallenge ? (
                    <button type="button" className="btn" onClick={handleRequestOtp} disabled={otpLoading}>
                      {otpLoading ? 'Dispatching 6-Digit OTP...' : `Step 2: Send 6-Digit Handover OTP to ${result.touristCode}`}
                    </button>
                  ) : (
                    <form onSubmit={handleVerifyOtp} style={{ display: 'grid', gap: '0.6rem' }}>
                      <div style={{ fontSize: '0.83rem', color: 'var(--muted)' }}>
                        Ask <strong>{result.fullName}</strong> for the 6-digit OTP shown on their Sovereign Tourist Pass (expires {new Date(otpChallenge.expiresAt).toLocaleTimeString()}).
                      </div>
                      <div style={{ display: 'flex', gap: '0.5rem' }}>
                        <input
                          className="input mono"
                          maxLength={6}
                          pattern="\d{6}"
                          placeholder="6-digit OTP"
                          value={otpCode}
                          onChange={(e) => setOtpCode(e.target.value)}
                          required
                        />
                        <button type="submit" className="btn" disabled={otpLoading}>
                          Verify &amp; Unlock Escrow
                        </button>
                      </div>
                    </form>
                  )}

                  {otpResult && (
                    <div className={otpResult.verified ? 'badge badge-ok' : 'badge badge-danger'} style={{ padding: '0.6rem 0.85rem' }}>
                      {otpResult.verified
                        ? '✓ 6-Digit OTP Verified — Bike Handover Logged & Rental Escrow RELEASED!'
                        : `Invalid OTP (${otpResult.remainingAttempts} attempts remaining)`}
                    </div>
                  )}
                </div>
              )}
            </div>
          )}
        </div>
      </div>

      <div className="card" style={{ marginTop: '1.25rem' }}>
        <h3 style={{ marginTop: 0 }}>Desk Verification Audit Log ({history.length})</h3>
        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th>Timestamp</th>
                <th>Visitor Code</th>
                <th>Desk Action</th>
                <th>Auth Mode</th>
                <th>Outcome</th>
                {persona === 'BIKE' && <th>6-Digit OTP</th>}
              </tr>
            </thead>
            <tbody>
              {history.map((row) => (
                <tr key={row.id}>
                  <td className="mono">{row.verifiedAt ? new Date(row.verifiedAt).toLocaleTimeString() : '—'}</td>
                  <td><code>{row.scannedCode || '—'}</code></td>
                  <td className="mono">{row.actionType}</td>
                  <td><code>{row.verificationMethod}</code></td>
                  <td>
                    <StatusBadge
                      status={row.resultValid ? 'VALID' : 'INVALID'}
                      label={row.resultValid ? 'VALID' : row.failureReason || 'REJECTED'}
                    />
                  </td>
                  {persona === 'BIKE' && <td>{row.otpVerified ? '✓ Verified' : 'Pending'}</td>}
                </tr>
              ))}
              {history.length === 0 && (
                <tr>
                  <td colSpan={persona === 'BIKE' ? 6 : 5} style={{ textAlign: 'center', color: 'var(--muted)' }}>
                    No verifications recorded at this desk yet.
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
