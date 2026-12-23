import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { verifyTourist } from '../../api/operatorApi.js';
import StatusBadge from '../../components/StatusBadge.jsx';

const ACTION_OPTIONS = [
  { value: 'HOTEL_CHECKIN', label: 'Hotel / Homestay Check-In' },
  { value: 'CAB_BOARDING', label: 'Cab / Transit Boarding' },
  { value: 'BIKE_RENTAL', label: 'Two-Wheeler / Bike Rental' },
  { value: 'GENERAL_VERIFY', label: 'General Spot Verification' },
];

const FAILURE_COPY = {
  NOT_FOUND: {
    title: 'Unregistered Tourist Credential',
    guidance:
      'No active SAFAR Digital ID matches this code. Do not proceed with check-in or vehicle handover; direct the guest to the nearest DoNER Tourism Safety Booth.',
  },
  REVOKED: {
    title: 'Credential Revoked by Safety Command',
    guidance:
      'This Digital ID was revoked by an authorized officer. Refuse service immediately and ask the guest to visit a Tourism Safety Booth.',
  },
  LOST: {
    title: 'Credential Reported Lost or Stolen',
    guidance:
      'The holder reported this Digital ID lost or stolen. Do not honor this QR or code; advise re-issuance at a Tourism Safety Booth.',
  },
  EXPIRED: {
    title: 'Digital ID Validity Window Expired',
    guidance:
      'The travel validity period on this Digital ID has lapsed. Direct the guest to renew validity at a Tourism Safety Booth.',
  },
  INVALID_SIGNATURE: {
    title: 'Tampered QR Signature Rejected',
    guidance:
      'Cryptographic HMAC verification failed on this QR token. Treat the credential as forged or corrupted and refuse check-in.',
  },
};

function getInitials(fullName) {
  if (!fullName) {
    return 'SF';
  }
  const parts = fullName.trim().split(/\s+/);
  return parts
    .slice(0, 2)
    .map((p) => p[0]?.toUpperCase() || '')
    .join('');
}

const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080').replace(/\/$/, '');

function resolvePhotoUrl(photoUrl) {
  if (!photoUrl) {
    return null;
  }
  return photoUrl.startsWith('/') && !photoUrl.startsWith('//')
    ? `${API_BASE_URL}${photoUrl}`
    : photoUrl;
}

function formatExpiry(isoString) {
  if (!isoString) {
    return '—';
  }
  try {
    return new Date(isoString).toLocaleDateString('en-IN', {
      day: '2-digit',
      month: 'short',
      year: 'numeric',
    });
  } catch {
    return isoString;
  }
}

export default function VerifyTouristPage() {
  const [rawInput, setRawInput] = useState('SAFAR-2026-0001');
  const [actionType, setActionType] = useState('HOTEL_CHECKIN');
  const [loading, setLoading] = useState(false);
  const [toastError, setToastError] = useState('');
  const [result, setResult] = useState(null);
  const [verifiedAction, setVerifiedAction] = useState('HOTEL_CHECKIN');
  const [photoFailed, setPhotoFailed] = useState(false);

  const runVerification = async (overrideInput) => {
    const candidate = (typeof overrideInput === 'string' ? overrideInput : rawInput).trim();
    if (!candidate) {
      setToastError('Enter a SAFAR tourist code (e.g. SAFAR-2026-0001) or signed QR token before verifying.');
      return;
    }

    setToastError('');
    setLoading(true);
    setPhotoFailed(false);

    try {
      const response = await verifyTourist({
        input: candidate,
        actionType,
      });
      setResult(response);
      setVerifiedAction(actionType);
    } catch (err) {
      const serverMessage =
        err?.response?.data?.message ||
        err?.message ||
        'Unable to reach SAFAR verification service. Check network connection and retry.';
      setToastError(serverMessage);
    } finally {
      setLoading(false);
    }
  };

  const handleSubmit = (event) => {
    event.preventDefault();
    runVerification();
  };

  const handleSamplePick = (sampleCode) => {
    setRawInput(sampleCode);
    runVerification(sampleCode);
  };

  const actionLabel = ACTION_OPTIONS.find((opt) => opt.value === verifiedAction)?.label || verifiedAction;
  const failureInfo = result && !result.valid
    ? FAILURE_COPY[result.reason] || {
        title: 'Verification Blocked',
        guidance: 'This credential could not be cleared. Do not proceed with check-in or handover.',
      }
    : null;

  const resolvedPhotoUrl = resolvePhotoUrl(result?.photoUrl);

  return (
    <div>
      <div className="safar-page-header">
        <div>
          <p className="safar-eyebrow">Operator Desk · SEC-1 Zero-PII Identity Clearance</p>
          <h1 className="safar-h1">Verify Tourist Digital ID</h1>
          <p className="safar-lead">
            Validate guest validity without collecting Aadhaar, passport photocopies, or personal phone numbers.
          </p>
        </div>
        <StatusBadge status="ACTIVE" label="ZERO-PII ENFORCED" />
      </div>

      {toastError && (
        <div
          role="alert"
          className="safar-card"
          style={{
            marginBottom: '1.1rem',
            padding: '0.8rem 1rem',
            borderColor: 'var(--safar-red-border)',
            background: 'var(--safar-red-bg)',
            color: '#991b1b',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            gap: '0.75rem',
          }}
        >
          <span style={{ fontSize: '0.88rem', fontWeight: 600 }}>{toastError}</span>
          <button
            type="button"
            onClick={() => setToastError('')}
            style={{
              background: 'transparent',
              border: 'none',
              color: '#991b1b',
              fontWeight: 700,
              cursor: 'pointer',
              fontSize: '0.85rem',
            }}
          >
            Dismiss
          </button>
        </div>
      )}

      <div className="safar-verify-grid">
        <form onSubmit={handleSubmit} className="safar-card" style={{ padding: '1.35rem' }}>
          <div style={{ marginBottom: '1rem' }}>
            <label htmlFor="checkpoint-action" className="safar-label">
              Checkpoint Purpose
            </label>
            <select
              id="checkpoint-action"
              className="safar-select"
              value={actionType}
              onChange={(e) => setActionType(e.target.value)}
              disabled={loading}
            >
              {ACTION_OPTIONS.map((opt) => (
                <option key={opt.value} value={opt.value}>
                  {opt.label}
                </option>
              ))}
            </select>
          </div>

          <div style={{ marginBottom: '1rem' }}>
            <label htmlFor="tourist-code-input" className="safar-label">
              Tourist Code or Signed QR Payload
            </label>
            <input
              id="tourist-code-input"
              type="text"
              className="safar-input safar-mono"
              value={rawInput}
              onChange={(e) => setRawInput(e.target.value)}
              placeholder="SAFAR-2026-0001"
              autoComplete="off"
              spellCheck={false}
              disabled={loading}
            />
            <span style={{ display: 'block', marginTop: '0.32rem', fontSize: '0.76rem', color: 'var(--safar-muted)' }}>
              Accepts manual code (<code className="safar-mono">SAFAR-2026-0001</code>) or dot-signed QR string.
            </span>
          </div>

          <button
            type="submit"
            className="safar-btn safar-btn-primary"
            style={{ width: '100%' }}
            disabled={loading}
          >
            {loading ? 'Verifying Credential...' : 'Verify Digital ID'}
          </button>

          <div
            style={{
              marginTop: '1.15rem',
              paddingTop: '1rem',
              borderTop: '1px solid var(--safar-border)',
            }}
          >
            <span
              className="safar-eyebrow"
              style={{ display: 'block', marginBottom: '0.5rem', fontSize: '0.68rem' }}
            >
              Quick Desk Test Presets
            </span>
            <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
              <button
                type="button"
                className="safar-btn safar-btn-outline"
                style={{ padding: '0.38rem 0.68rem', fontSize: '0.78rem' }}
                onClick={() => handleSamplePick('SAFAR-2026-0001')}
                disabled={loading}
              >
                SAFAR-2026-0001 (Valid)
              </button>
              <button
                type="button"
                className="safar-btn safar-btn-outline"
                style={{ padding: '0.38rem 0.68rem', fontSize: '0.78rem' }}
                onClick={() => handleSamplePick('SAFAR-2026-9999')}
                disabled={loading}
              >
                SAFAR-2026-9999 (Blocked)
              </button>
            </div>
          </div>
        </form>

        <div>
          {loading && (
            <section
              className="safar-card"
              style={{ padding: '2.25rem 1.5rem', textAlign: 'center' }}
              aria-live="polite"
            >
              <p className="safar-eyebrow" style={{ marginBottom: '0.4rem' }}>
                Contacting Identity Registry
              </p>
              <p style={{ margin: 0, fontWeight: 600, color: 'var(--safar-navy)' }}>
                Checking live revocation status and masked clearance fields...
              </p>
            </section>
          )}

          {!loading && !result && (
            <section className="safar-card" style={{ padding: '1.85rem 1.6rem' }}>
              <p className="safar-eyebrow">Awaiting Scan or Code Entry</p>
              <h2
                style={{
                  fontFamily: 'var(--font-display)',
                  fontSize: '1.18rem',
                  margin: '0 0 0.45rem',
                  color: 'var(--safar-navy)',
                }}
              >
                Ready to inspect guest Digital ID
              </h2>
              <p style={{ margin: '0 0 1rem', fontSize: '0.9rem', color: 'var(--safar-muted)' }}>
                Enter a tourist code on the left and select <strong>Verify Digital ID</strong>. Only the 8 whitelisted
                clearance attributes are returned to operator terminals.
              </p>
              <div
                className="safar-mono"
                style={{
                  padding: '0.65rem 0.85rem',
                  borderRadius: '7px',
                  background: '#edf2f8',
                  fontSize: '0.76rem',
                  color: 'var(--safar-navy)',
                }}
              >
                WHITELISTED KEYS: valid · reason · touristCode · fullName · photoUrl · status · expiresAt · verificationMethod
              </div>
            </section>
          )}

          {!loading && result && result.valid && (
            <article
              className="safar-card"
              data-testid="verify-valid-card"
              style={{
                overflow: 'hidden',
                border: '2px solid var(--safar-green)',
              }}
            >
              <div
                style={{
                  background: 'var(--safar-green)',
                  color: '#ffffff',
                  padding: '0.75rem 1.35rem',
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'space-between',
                  gap: '0.75rem',
                  flexWrap: 'wrap',
                }}
              >
                <div style={{ fontFamily: 'var(--font-display)', fontWeight: 800, letterSpacing: '0.02em' }}>
                  IDENTITY CLEARED · AUTHORIZED TO PROCEED
                </div>
                <span
                  className="safar-mono"
                  style={{
                    fontSize: '0.75rem',
                    fontWeight: 700,
                    padding: '0.2rem 0.55rem',
                    borderRadius: '999px',
                    background: 'rgba(255,255,255,0.2)',
                  }}
                >
                  {result.verificationMethod}
                </span>
              </div>

              <div style={{ padding: '1.4rem 1.35rem' }}>
                <div style={{ display: 'flex', gap: '1.15rem', alignItems: 'center', flexWrap: 'wrap' }}>
                  {resolvedPhotoUrl && !photoFailed ? (
                    <img
                      src={resolvedPhotoUrl}
                      alt={`Verified photo for ${result.fullName}`}
                      onError={() => setPhotoFailed(true)}
                      style={{
                        width: '76px',
                        height: '76px',
                        borderRadius: '10px',
                        objectFit: 'cover',
                        border: '2px solid var(--safar-green-border)',
                      }}
                    />
                  ) : (
                    <div
                      aria-label="Verified tourist avatar"
                      style={{
                        width: '76px',
                        height: '76px',
                        borderRadius: '10px',
                        background: 'var(--safar-green-bg)',
                        border: '2px solid var(--safar-green-border)',
                        color: 'var(--safar-green)',
                        display: 'grid',
                        placeItems: 'center',
                        fontFamily: 'var(--font-display)',
                        fontWeight: 800,
                        fontSize: '1.45rem',
                      }}
                    >
                      {getInitials(result.fullName)}
                    </div>
                  )}

                  <div style={{ flex: 1, minWidth: '210px' }}>
                    <div style={{ display: 'flex', alignItems: 'center', gap: '0.6rem', flexWrap: 'wrap' }}>
                      <h2
                        style={{
                          margin: 0,
                          fontFamily: 'var(--font-display)',
                          fontSize: '1.4rem',
                          color: 'var(--safar-ink)',
                        }}
                      >
                        {result.fullName}
                      </h2>
                      <StatusBadge status={result.status} />
                    </div>
                    <div
                      className="safar-mono"
                      style={{
                        marginTop: '0.3rem',
                        fontSize: '0.95rem',
                        fontWeight: 700,
                        color: 'var(--safar-navy)',
                      }}
                    >
                      {result.touristCode}
                    </div>
                  </div>
                </div>

                <dl
                  style={{
                    margin: '1.2rem 0',
                    padding: '0.95rem 1rem',
                    borderRadius: '8px',
                    background: 'var(--safar-green-bg)',
                    border: '1px solid var(--safar-green-border)',
                    display: 'grid',
                    gridTemplateColumns: 'repeat(auto-fit, minmax(160px, 1fr))',
                    gap: '0.85rem',
                  }}
                >
                  <div>
                    <dt className="safar-eyebrow" style={{ marginBottom: '0.15rem' }}>Valid Until</dt>
                    <dd className="safar-mono" style={{ margin: 0, fontWeight: 700, fontSize: '0.9rem' }}>
                      {formatExpiry(result.expiresAt)}
                    </dd>
                  </div>
                  <div>
                    <dt className="safar-eyebrow" style={{ marginBottom: '0.15rem' }}>Verification Channel</dt>
                    <dd className="safar-mono" style={{ margin: 0, fontWeight: 700, fontSize: '0.9rem' }}>
                      {result.verificationMethod}
                    </dd>
                  </div>
                  <div>
                    <dt className="safar-eyebrow" style={{ marginBottom: '0.15rem' }}>Checkpoint Logged</dt>
                    <dd style={{ margin: 0, fontWeight: 700, fontSize: '0.88rem' }}>{actionLabel}</dd>
                  </div>
                </dl>

                <div
                  style={{
                    padding: '0.7rem 0.9rem',
                    borderRadius: '7px',
                    background: '#f1f5f9',
                    border: '1px dashed #94a3b8',
                    fontSize: '0.77rem',
                    color: '#334155',
                    marginBottom: '1.1rem',
                  }}
                >
                  <strong className="safar-mono">SEC-1 PRIVACY SEAL:</strong>{' '}
                  <span className="safar-mono">
                    GOVT_ID=[WITHHELD] · PHONE=[WITHHELD] · EMERGENCY_CONTACT=[WITHHELD]
                  </span>
                </div>

                <div style={{ display: 'flex', gap: '0.65rem', flexWrap: 'wrap' }}>
                  <Link
                    to={`/operator/form3/${encodeURIComponent(result.touristCode)}`}
                    className="safar-btn safar-btn-outline"
                    style={{ textDecoration: 'none', fontSize: '0.84rem' }}
                  >
                    Open Form III Pre-Fill
                  </Link>
                  <Link
                    to="/operator/trips"
                    className="safar-btn safar-btn-outline"
                    style={{ textDecoration: 'none', fontSize: '0.84rem' }}
                  >
                    Assign Cab Route
                  </Link>
                </div>
              </div>
            </article>
          )}

          {!loading && result && !result.valid && (
            <article
              className="safar-card"
              data-testid="verify-blocked-card"
              role="alert"
              style={{
                overflow: 'hidden',
                border: '2px solid var(--safar-red)',
              }}
            >
              <div
                style={{
                  background: 'var(--safar-red)',
                  color: '#ffffff',
                  padding: '0.75rem 1.35rem',
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'space-between',
                  gap: '0.75rem',
                  flexWrap: 'wrap',
                }}
              >
                <div style={{ fontFamily: 'var(--font-display)', fontWeight: 800, letterSpacing: '0.02em' }}>
                  DO NOT CHECK IN · VERIFICATION BLOCKED
                </div>
                <span
                  className="safar-mono"
                  style={{
                    fontSize: '0.75rem',
                    fontWeight: 700,
                    padding: '0.2rem 0.55rem',
                    borderRadius: '999px',
                    background: 'rgba(255,255,255,0.2)',
                  }}
                >
                  REASON: {result.reason}
                </span>
              </div>

              <div style={{ padding: '1.4rem 1.35rem', background: 'var(--safar-red-bg)' }}>
                <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: '0.75rem', flexWrap: 'wrap' }}>
                  <h2
                    style={{
                      margin: 0,
                      fontFamily: 'var(--font-display)',
                      fontSize: '1.3rem',
                      color: '#991b1b',
                    }}
                  >
                    {failureInfo.title}
                  </h2>
                  <StatusBadge status={result.reason || 'BLOCKED'} />
                </div>

                <p className="safar-mono" style={{ margin: '0.45rem 0 0.9rem', fontWeight: 700, color: '#7f1d1d' }}>
                  Scanned Code: {result.touristCode} · Channel: {result.verificationMethod}
                </p>

                <p style={{ margin: 0, fontSize: '0.92rem', color: '#7f1d1d', lineHeight: 1.55 }}>
                  {failureInfo.guidance}
                </p>
              </div>
            </article>
          )}
        </div>
      </div>
    </div>
  );
}
