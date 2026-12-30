import React, { useCallback, useEffect, useState } from 'react';
import { QRCodeSVG } from 'qrcode.react';
import {
  fetchProtectedPhotoBlobUrl,
  issueTouristJson,
  issueTouristMultipart,
  listBoothTourists,
  triggerBoothOutboxSync,
  updateBoothTouristStatus,
} from '../../api/boothApi';
import StatusBadge from '../../components/StatusBadge';

const INITIAL_FORM = {
  fullName: '',
  nationality: 'GB',
  docType: 'PASSPORT',
  docNumber: '',
  phone: '+91-98630-55110',
  emergencyContact: '+91-98630-99001',
  validDays: 14,
  safePin: '1234',
  distressPin: '9999',
  trackingConsent: true,
  username: '',
  password: '',
};

export default function BoothIssuePage() {
  const [form, setForm] = useState(INITIAL_FORM);
  const [photoFile, setPhotoFile] = useState(null);
  const [issuedPass, setIssuedPass] = useState(null);
  const [photoPreviewUrl, setPhotoPreviewUrl] = useState(null);
  const [tourists, setTourists] = useState([]);
  const [searchQuery, setSearchQuery] = useState('');
  const [loading, setLoading] = useState(false);
  const [syncing, setSyncing] = useState(false);
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');

  const refreshDirectory = useCallback(async (q = '') => {
    try {
      const rows = await listBoothTourists(q);
      setTourists(Array.isArray(rows) ? rows : []);
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'Failed to load issued Digital IDs');
    }
  }, []);

  useEffect(() => {
    refreshDirectory('');
  }, [refreshDirectory]);

  useEffect(() => {
    let currentObjectUrl = null;
    if (issuedPass?.photoUrl) {
      fetchProtectedPhotoBlobUrl(issuedPass.photoUrl)
        .then((blobUrl) => {
          currentObjectUrl = blobUrl;
          setPhotoPreviewUrl(blobUrl);
        })
        .catch(() => setPhotoPreviewUrl(null));
    } else {
      setPhotoPreviewUrl(null);
    }
    return () => {
      if (currentObjectUrl) URL.revokeObjectURL(currentObjectUrl);
    };
  }, [issuedPass?.photoUrl]);

  const handleIssue = async (e) => {
    e.preventDefault();
    setError('');
    setMessage('');
    if (form.safePin === form.distressPin) {
      setError('Safe PIN and Silent-Distress PIN must be distinct.');
      return;
    }
    setLoading(true);
    try {
      const payload = {
        fullName: form.fullName.trim(),
        nationality: form.nationality.trim().toUpperCase(),
        docType: form.docType,
        docNumber: form.docNumber.trim(),
        phone: form.phone.trim(),
        emergencyContact: form.emergencyContact.trim() || null,
        validDays: Number(form.validDays) || 14,
        safePin: form.safePin.trim(),
        distressPin: form.distressPin.trim(),
        trackingConsent: Boolean(form.trackingConsent),
        username: form.username.trim() || null,
        password: form.password.trim() || null,
      };

      const created = photoFile
        ? await issueTouristMultipart(payload, photoFile)
        : await issueTouristJson(payload);

      setIssuedPass(created);
      setMessage(`Issued ${created.touristCode} with AES-256-GCM encrypted ID & HMAC-SHA256 QR token.`);
      setForm({ ...INITIAL_FORM, docNumber: '' });
      setPhotoFile(null);
      await refreshDirectory(searchQuery);
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'Issuance failed');
    } finally {
      setLoading(false);
    }
  };

  const handleOutboxSync = async () => {
    setSyncing(true);
    setError('');
    try {
      await triggerBoothOutboxSync();
      await refreshDirectory(searchQuery);
      setMessage('Blockchain outbox sync completed — pending IDs anchored.');
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'Outbox sync failed');
    } finally {
      setSyncing(false);
    }
  };

  const handleStatusChange = async (touristCode, nextStatus) => {
    setError('');
    setMessage('');
    try {
      const updated = await updateBoothTouristStatus(touristCode, nextStatus);
      if (issuedPass?.touristCode === touristCode) {
        setIssuedPass((prev) => ({ ...prev, ...updated }));
      }
      setMessage(`Updated ${touristCode} status to ${nextStatus} (active JWT cache evicted immediately).`);
      await refreshDirectory(searchQuery);
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'Status update failed');
    }
  };

  const copyQrToken = (token) => {
    if (!token || !navigator?.clipboard) return;
    navigator.clipboard.writeText(token);
    setMessage('Copied signed QR token to clipboard — ready to paste in Operator Verify.');
  };

  return (
    <div className="page-shell">
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '0.75rem', marginBottom: '1rem' }}>
        <div>
          <h2 style={{ margin: 0 }}>Tourism Booth — Zero-PII Digital Tourist ID Issuance</h2>
          <span style={{ color: 'var(--muted)', fontSize: '0.88rem' }}>
            AES-256-GCM Encrypted KYC · HMAC-SHA256 Blind Index Deduplication (`P1`) · Instant JWT Cutoff on Revoke (`P3`)
          </span>
        </div>
        <button type="button" className="btn btn-outline" onClick={handleOutboxSync} disabled={syncing}>
          {syncing ? 'Syncing Chain...' : 'Anchor Pending Blockchain Outbox'}
        </button>
      </div>

      {message && <div className="badge badge-ok" style={{ padding: '0.6rem 0.9rem', marginBottom: '1rem' }}>{message}</div>}
      {error && <div className="badge badge-danger" style={{ padding: '0.6rem 0.9rem', marginBottom: '1rem' }}>{error}</div>}

      <div className="grid-2">
        <div className="card">
          <h3 style={{ marginTop: 0 }}>Issue New Digital Tourist Pass</h3>
          <form onSubmit={handleIssue} style={{ display: 'grid', gap: '0.8rem' }}>
            <div className="grid-2" style={{ gap: '0.75rem' }}>
              <div>
                <label className="label">Full Legal Name</label>
                <input
                  className="input"
                  value={form.fullName}
                  onChange={(e) => setForm({ ...form, fullName: e.target.value })}
                  placeholder="e.g. Aarav Sharma"
                  required
                />
              </div>
              <div>
                <label className="label">Nationality (2-Letter ISO)</label>
                <input
                  className="input"
                  maxLength={2}
                  value={form.nationality}
                  onChange={(e) => setForm({ ...form, nationality: e.target.value.toUpperCase() })}
                  placeholder="IN or GB"
                  required
                />
              </div>
            </div>

            <div className="grid-2" style={{ gap: '0.75rem' }}>
              <div>
                <label className="label">Document Type</label>
                <select
                  className="select"
                  value={form.docType}
                  onChange={(e) => setForm({ ...form, docType: e.target.value })}
                >
                  <option value="PASSPORT">Passport</option>
                  <option value="AADHAAR">Aadhaar</option>
                  <option value="DRIVING_LICENSE">Driving License</option>
                  <option value="VOTER_ID">Voter ID</option>
                </select>
              </div>
              <div>
                <label className="label">Document Number (Encrypted at Rest)</label>
                <input
                  className="input"
                  value={form.docNumber}
                  onChange={(e) => setForm({ ...form, docNumber: e.target.value })}
                  placeholder="Encrypted via AES-256-GCM"
                  required
                />
              </div>
            </div>

            <div className="grid-2" style={{ gap: '0.75rem' }}>
              <div>
                <label className="label">Tourist Phone</label>
                <input
                  className="input"
                  value={form.phone}
                  onChange={(e) => setForm({ ...form, phone: e.target.value })}
                  required
                />
              </div>
              <div>
                <label className="label">Emergency Contact</label>
                <input
                  className="input"
                  value={form.emergencyContact}
                  onChange={(e) => setForm({ ...form, emergencyContact: e.target.value })}
                />
              </div>
            </div>

            <div className="grid-3" style={{ gap: '0.75rem' }}>
              <div>
                <label className="label">Safe PIN (4-6 digits)</label>
                <input
                  className="input"
                  type="password"
                  pattern="\d{4,6}"
                  value={form.safePin}
                  onChange={(e) => setForm({ ...form, safePin: e.target.value })}
                  required
                />
              </div>
              <div>
                <label className="label">Silent Distress PIN</label>
                <input
                  className="input"
                  type="password"
                  pattern="\d{4,6}"
                  value={form.distressPin}
                  onChange={(e) => setForm({ ...form, distressPin: e.target.value })}
                  required
                />
              </div>
              <div>
                <label className="label">Valid Days</label>
                <input
                  className="input"
                  type="number"
                  min={1}
                  max={365}
                  value={form.validDays}
                  onChange={(e) => setForm({ ...form, validDays: e.target.value })}
                  required
                />
              </div>
            </div>

            <div className="grid-2" style={{ gap: '0.75rem' }}>
              <div>
                <label className="label">Optional Login Username</label>
                <input
                  className="input"
                  value={form.username}
                  onChange={(e) => setForm({ ...form, username: e.target.value })}
                  placeholder="Auto-generated if blank"
                />
              </div>
              <div>
                <label className="label">Verified Photo (&le;5MB, Auth-Protected)</label>
                <input
                  className="input"
                  type="file"
                  accept="image/jpeg,image/png,image/webp"
                  onChange={(e) => setPhotoFile(e.target.files?.[0] || null)}
                />
              </div>
            </div>

            <label style={{ display: 'flex', alignItems: 'center', gap: '0.5rem', fontSize: '0.88rem' }}>
              <input
                type="checkbox"
                checked={form.trackingConsent}
                onChange={(e) => setForm({ ...form, trackingConsent: e.target.checked })}
              />
              Opt-in to live PostGIS corridor route &amp; dead-zone safety telemetry
            </label>

            <button type="submit" className="btn" disabled={loading}>
              {loading ? 'Issuing Encrypted Pass...' : 'Issue Digital Tourist ID'}
            </button>
          </form>
        </div>

        <div className="card" style={{ display: 'flex', flexDirection: 'column', gap: '0.9rem' }}>
          <h3 style={{ marginTop: 0, marginBottom: 0 }}>Digital Pass &amp; Signed QR Preview</h3>
          {!issuedPass ? (
            <p style={{ color: 'var(--muted)', fontSize: '0.9rem' }}>
              Issue a new pass or select any row from the directory below to inspect its signed HMAC-SHA256 QR token and blockchain anchor status.
            </p>
          ) : (
            <div style={{ display: 'grid', gap: '0.85rem' }}>
              <div style={{ display: 'flex', gap: '1rem', alignItems: 'center', flexWrap: 'wrap', background: 'var(--surface-alt)', padding: '1rem', borderRadius: '0.65rem' }}>
                {issuedPass.qrToken ? (
                  <div style={{ background: '#fff', padding: '0.6rem', borderRadius: '0.5rem', border: '1px solid var(--border)' }}>
                    <QRCodeSVG value={issuedPass.qrToken} size={142} />
                  </div>
                ) : (
                  <div className="badge badge-danger">QR Disabled ({issuedPass.status})</div>
                )}

                <div style={{ flex: 1, minWidth: 200, display: 'grid', gap: '0.35rem', fontSize: '0.88rem' }}>
                  <div style={{ display: 'flex', gap: '0.45rem', alignItems: 'center', flexWrap: 'wrap' }}>
                    <strong style={{ fontSize: '1.05rem' }}>{issuedPass.touristCode}</strong>
                    <StatusBadge status={issuedPass.status} />
                    <StatusBadge status={issuedPass.chainSyncStatus} />
                  </div>
                  <div><strong>Name:</strong> {issuedPass.fullName} ({issuedPass.nationality}{issuedPass.isForeign ? ' · Foreign' : ' · Domestic'})</div>
                  <div><strong>Doc Type:</strong> {issuedPass.docType} (Raw ID Never Exposed)</div>
                  <div><strong>Expires:</strong> {issuedPass.expiresAt ? new Date(issuedPass.expiresAt).toUTCString() : '—'}</div>
                  {issuedPass.username && (
                    <div style={{ background: '#fff', padding: '0.4rem 0.6rem', borderRadius: '0.4rem', border: '1px dashed var(--brand)' }}>
                      <strong>App Login:</strong> <code>{issuedPass.username}</code> / <code>{issuedPass.temporaryPassword || '(existing)'}</code>
                    </div>
                  )}
                </div>

                {photoPreviewUrl && (
                  <img
                    src={photoPreviewUrl}
                    alt="Verified Tourist"
                    style={{ width: 76, height: 76, objectFit: 'cover', borderRadius: '0.5rem', border: '1px solid var(--border)' }}
                  />
                )}
              </div>

              <div style={{ fontSize: '0.8rem', color: 'var(--muted)', wordBreak: 'break-all' }}>
                <div><strong>SHA-256 Record Hash:</strong> <code>{issuedPass.recordHash}</code></div>
                {issuedPass.blockchainTxHash && (
                  <div><strong>Blockchain Tx:</strong> <code>{issuedPass.blockchainTxHash}</code></div>
                )}
              </div>

              {issuedPass.qrToken && (
                <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
                  <button type="button" className="btn btn-outline" onClick={() => copyQrToken(issuedPass.qrToken)}>
                    Copy Signed QR Token
                  </button>
                </div>
              )}
            </div>
          )}
        </div>
      </div>

      <div className="card" style={{ marginTop: '1.25rem' }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '0.75rem', flexWrap: 'wrap', marginBottom: '0.9rem' }}>
          <h3 style={{ margin: 0 }}>Issued Digital Tourist IDs Directory</h3>
          <form
            onSubmit={(e) => {
              e.preventDefault();
              refreshDirectory(searchQuery);
            }}
            style={{ display: 'flex', gap: '0.5rem' }}
          >
            <input
              className="input"
              style={{ width: 250 }}
              placeholder="Search code or name..."
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
            />
            <button type="submit" className="btn btn-outline">Search</button>
          </form>
        </div>

        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th>Tourist Code</th>
                <th>Full Name</th>
                <th>Nat.</th>
                <th>Status</th>
                <th>Blockchain</th>
                <th>Consent</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {tourists.map((t) => (
                <tr key={t.touristCode}>
                  <td><code>{t.touristCode}</code></td>
                  <td>{t.fullName}</td>
                  <td>{t.nationality}</td>
                  <td><StatusBadge status={t.status} /></td>
                  <td><StatusBadge status={t.chainSyncStatus} /></td>
                  <td>{t.trackingConsent ? 'Yes' : 'No'}</td>
                  <td style={{ display: 'flex', gap: '0.35rem', flexWrap: 'wrap' }}>
                    <button type="button" className="btn btn-outline" style={{ padding: '0.28rem 0.55rem', fontSize: '0.78rem' }} onClick={() => setIssuedPass(t)}>
                      View QR
                    </button>
                    {t.status === 'ACTIVE' ? (
                      <>
                        <button type="button" className="btn btn-danger" style={{ padding: '0.28rem 0.55rem', fontSize: '0.78rem' }} onClick={() => handleStatusChange(t.touristCode, 'REVOKED')}>
                          Revoke
                        </button>
                        <button type="button" className="btn btn-outline" style={{ padding: '0.28rem 0.55rem', fontSize: '0.78rem' }} onClick={() => handleStatusChange(t.touristCode, 'LOST')}>
                          Mark Lost
                        </button>
                      </>
                    ) : (
                      <button type="button" className="btn btn-outline" style={{ padding: '0.28rem 0.55rem', fontSize: '0.78rem' }} onClick={() => handleStatusChange(t.touristCode, 'ACTIVE')}>
                        Reactivate
                      </button>
                    )}
                  </td>
                </tr>
              ))}
              {tourists.length === 0 && (
                <tr>
                  <td colSpan={7} style={{ textAlign: 'center', color: 'var(--muted)' }}>No Digital Tourist IDs found.</td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
