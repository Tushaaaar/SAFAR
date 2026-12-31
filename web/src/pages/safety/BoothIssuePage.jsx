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
import { useAuth } from '../../auth/AuthContext';
import StatusBadge from '../../components/StatusBadge';
import { emitToast } from '../../components/ToastHost';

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
  const { workspace, refreshWorkspace } = useAuth();
  const [form, setForm] = useState(INITIAL_FORM);
  const [photoFile, setPhotoFile] = useState(null);
  const [issuedPass, setIssuedPass] = useState(null);
  const [photoPreviewUrl, setPhotoPreviewUrl] = useState(null);
  const [tourists, setTourists] = useState([]);
  const [searchQuery, setSearchQuery] = useState('');
  const [loading, setLoading] = useState(false);
  const [syncing, setSyncing] = useState(false);
  const [error, setError] = useState('');

  const refreshDirectory = useCallback(async (q = '') => {
    try {
      const rows = await listBoothTourists(q);
      const list = Array.isArray(rows) ? rows : [];
      setTourists(list);
      setIssuedPass((prev) => prev || list[0] || null);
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
      emitToast(`Issued ${created.touristCode} — encrypted KYC stored & QR signed.`);
      setForm({ ...INITIAL_FORM, docNumber: '' });
      setPhotoFile(null);
      await Promise.all([refreshDirectory(searchQuery), refreshWorkspace?.()]);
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
      await Promise.all([refreshDirectory(searchQuery), refreshWorkspace?.()]);
      emitToast('Blockchain outbox anchored to TouristIdRegistry.');
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'Outbox sync failed');
    } finally {
      setSyncing(false);
    }
  };

  const handleStatusChange = async (touristCode, nextStatus) => {
    setError('');
    try {
      const updated = await updateBoothTouristStatus(touristCode, nextStatus);
      if (issuedPass?.touristCode === touristCode) {
        setIssuedPass((prev) => ({ ...prev, ...updated }));
      }
      emitToast(`${touristCode} marked ${nextStatus} — active JWT session revoked immediately.`);
      await Promise.all([refreshDirectory(searchQuery), refreshWorkspace?.()]);
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'Status update failed');
    }
  };

  const copyQrToken = (token) => {
    if (!token || !navigator?.clipboard) return;
    navigator.clipboard.writeText(token);
    emitToast('Signed QR payload copied to clipboard.');
  };

  const metrics = workspace?.metrics || {};
  const pendingCount = tourists.filter((t) => t.chainSyncStatus === 'PENDING').length;

  return (
    <div className="page-shell">
      <div className="workspace-hero no-print">
        <div>
          <div className="eyebrow">ISOLATED BOOTH WORKSTATION · {metrics.station || 'ENTRY KIOSK'}</div>
          <h2 style={{ margin: 0 }}>{workspace?.workspaceTitle || 'Border & Airport Digital ID Kiosk'}</h2>
          <div style={{ color: 'var(--muted)', fontSize: '0.88rem', marginTop: '0.2rem' }}>
            {workspace?.workspaceSubtitle}
          </div>
        </div>
        <div style={{ display: 'flex', gap: '0.55rem', flexWrap: 'wrap' }}>
          <button type="button" className="btn" onClick={handleOutboxSync} disabled={syncing}>
            {syncing ? 'Anchoring Outbox...' : `Anchor Outbox (${pendingCount} Pending)`}
          </button>
          {issuedPass && (
            <button type="button" className="btn btn-outline" onClick={() => window.print()}>
              Print Visitor Pass
            </button>
          )}
        </div>
      </div>

      <div className="kpi-strip no-print">
        <div className="kpi-card">
          <div className="kpi-label">Total Passes Issued</div>
          <div className="kpi-value">{metrics.totalIssued ?? tourists.length}</div>
        </div>
        <div className="kpi-card">
          <div className="kpi-label">Active Corridor Passes</div>
          <div className="kpi-value" style={{ color: 'var(--ok)' }}>
            {metrics.activePasses ?? tourists.filter((t) => t.status === 'ACTIVE').length}
          </div>
        </div>
        <div className="kpi-card">
          <div className="kpi-label">Pending Chain Outbox</div>
          <div className="kpi-value" style={{ color: 'var(--warn)' }}>
            {metrics.pendingChainAnchors ?? pendingCount}
          </div>
        </div>
        <div className="kpi-card">
          <div className="kpi-label">Revoked / Lost Shielded</div>
          <div className="kpi-value" style={{ color: 'var(--danger)' }}>
            {metrics.revokedOrLostPasses ?? tourists.filter((t) => t.status !== 'ACTIVE').length}
          </div>
        </div>
      </div>

      {error && <div className="badge badge-danger no-print" style={{ padding: '0.6rem 0.9rem', marginBottom: '1rem' }}>{error}</div>}

      <div className="grid-2">
        <div className="card no-print">
          <div className="eyebrow">Step 1 · Encrypted KYC Intake</div>
          <h3 style={{ marginTop: 0 }}>Register Visitor &amp; Issue Sovereign Pass</h3>
          <form onSubmit={handleIssue} style={{ display: 'grid', gap: '0.82rem' }}>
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
                <label className="label">Nationality (ISO-2)</label>
                <input
                  className="input mono"
                  maxLength={2}
                  value={form.nationality}
                  onChange={(e) => setForm({ ...form, nationality: e.target.value.toUpperCase() })}
                  placeholder="IN / GB"
                  required
                />
              </div>
            </div>

            <div className="grid-2" style={{ gap: '0.75rem' }}>
              <div>
                <label className="label">Verified Document Type</label>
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
                <label className="label">Document Number (AES-256-GCM Vault)</label>
                <input
                  className="input mono"
                  value={form.docNumber}
                  onChange={(e) => setForm({ ...form, docNumber: e.target.value })}
                  placeholder="Never exposed to operators"
                  required
                />
              </div>
            </div>

            <div className="grid-2" style={{ gap: '0.75rem' }}>
              <div>
                <label className="label">Visitor Mobile</label>
                <input
                  className="input mono"
                  value={form.phone}
                  onChange={(e) => setForm({ ...form, phone: e.target.value })}
                  required
                />
              </div>
              <div>
                <label className="label">Next-of-Kin Emergency Contact</label>
                <input
                  className="input mono"
                  value={form.emergencyContact}
                  onChange={(e) => setForm({ ...form, emergencyContact: e.target.value })}
                />
              </div>
            </div>

            <div className="grid-3" style={{ gap: '0.75rem' }}>
              <div>
                <label className="label">Safe PIN</label>
                <input
                  className="input mono"
                  type="password"
                  pattern="\d{4,6}"
                  value={form.safePin}
                  onChange={(e) => setForm({ ...form, safePin: e.target.value })}
                  required
                />
              </div>
              <div>
                <label className="label">Coercion Distress PIN</label>
                <input
                  className="input mono"
                  type="password"
                  pattern="\d{4,6}"
                  value={form.distressPin}
                  onChange={(e) => setForm({ ...form, distressPin: e.target.value })}
                  required
                />
              </div>
              <div>
                <label className="label">Validity (Days)</label>
                <input
                  className="input mono"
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
                <label className="label">Optional App Login Handle</label>
                <input
                  className="input mono"
                  value={form.username}
                  onChange={(e) => setForm({ ...form, username: e.target.value })}
                  placeholder="Auto-assigned if blank"
                />
              </div>
              <div>
                <label className="label">Booth Portrait (&le;5MB, Auth-Protected)</label>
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
              Visitor consents to Meghalaya hill-corridor route &amp; dead-zone safety watch
            </label>

            <button type="submit" className="btn" disabled={loading}>
              {loading ? 'Encrypting & Signing QR...' : 'Issue Sovereign Digital Tourist Pass'}
            </button>
          </form>
        </div>

        <div className="card print-sheet" style={{ display: 'flex', flexDirection: 'column', justifyContent: 'space-between', gap: '1rem' }}>
          <div>
            <div className="eyebrow">Step 2 · Printable Sovereign Credential</div>
            <h3 style={{ marginTop: 0 }}>Issued Digital Pass Card</h3>

            {!issuedPass ? (
              <p style={{ color: 'var(--muted)' }}>Issue a new pass or select any visitor below.</p>
            ) : (
              <div style={{ display: 'grid', gap: '0.9rem' }}>
                <div className="sovereign-pass" style={{ background: 'linear-gradient(135deg, #111f4d 0%, #1e3a8a 60%, #1d4ed8 100%)' }}>
                  <div className="sovereign-pass-strip">
                    MEGHALAYA TOURISM SAFETY AUTHORITY · ZERO-PII CREDENTIAL
                  </div>
                  <div style={{ display: 'flex', gap: '1.1rem', alignItems: 'center', flexWrap: 'wrap' }}>
                    {issuedPass.qrToken ? (
                      <div style={{ background: '#ffffff', padding: '0.6rem', borderRadius: '0.6rem' }}>
                        <QRCodeSVG value={issuedPass.qrToken} size={138} />
                      </div>
                    ) : (
                      <div className="badge badge-danger">QR DISABLED ({issuedPass.status})</div>
                    )}

                    <div style={{ flex: 1, minWidth: 195, display: 'grid', gap: '0.32rem', fontSize: '0.88rem' }}>
                      <div className="mono" style={{ fontSize: '1.15rem', fontWeight: 700 }}>
                        {issuedPass.touristCode}
                      </div>
                      <div style={{ fontSize: '1.02rem', fontWeight: 700 }}>{issuedPass.fullName}</div>
                      <div style={{ opacity: 0.86 }}>
                        Nationality: <strong>{issuedPass.nationality}</strong> ({issuedPass.isForeign ? 'Foreign' : 'Domestic'}) · KYC: {issuedPass.docType}
                      </div>
                      <div style={{ opacity: 0.86 }}>
                        Valid Until: {issuedPass.expiresAt ? new Date(issuedPass.expiresAt).toUTCString() : '—'}
                      </div>
                      <div style={{ display: 'flex', gap: '0.4rem', marginTop: '0.25rem', flexWrap: 'wrap' }}>
                        <StatusBadge status={issuedPass.status} />
                        <StatusBadge status={issuedPass.chainSyncStatus} />
                      </div>
                    </div>

                    {photoPreviewUrl && (
                      <img
                        src={photoPreviewUrl}
                        alt="Visitor Portrait"
                        style={{ width: 78, height: 78, objectFit: 'cover', borderRadius: '0.6rem', border: '2px solid rgba(255,255,255,0.5)' }}
                      />
                    )}
                  </div>
                </div>

                {issuedPass.username && (
                  <div style={{ background: 'var(--surface-alt)', padding: '0.75rem 0.9rem', borderRadius: '0.6rem', border: '1px dashed var(--brand)', fontSize: '0.86rem' }}>
                    <strong>Visitor App Login Handout:</strong> Username <code>{issuedPass.username}</code> · Temporary Password{' '}
                    <code>{issuedPass.temporaryPassword || '(unchanged)'}</code>
                  </div>
                )}

                <div className="mono" style={{ fontSize: '0.75rem', color: 'var(--muted)', wordBreak: 'break-all' }}>
                  <div>SHA-256 Digest: {issuedPass.recordHash}</div>
                  {issuedPass.blockchainTxHash && <div>Registry Tx: {issuedPass.blockchainTxHash}</div>}
                </div>
              </div>
            )}
          </div>

          {issuedPass?.qrToken && (
            <div className="no-print" style={{ display: 'flex', gap: '0.55rem', flexWrap: 'wrap' }}>
              <button type="button" className="btn btn-outline" onClick={() => copyQrToken(issuedPass.qrToken)}>
                Copy Signed QR Token
              </button>
            </div>
          )}
        </div>
      </div>

      <div className="card no-print" style={{ marginTop: '1.25rem' }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '0.75rem', flexWrap: 'wrap', marginBottom: '0.9rem' }}>
          <h3 style={{ margin: 0 }}>Kiosk Issued Passes Registry ({tourists.length})</h3>
          <form
            onSubmit={(e) => {
              e.preventDefault();
              refreshDirectory(searchQuery);
            }}
            style={{ display: 'flex', gap: '0.5rem' }}
          >
            <input
              className="input"
              style={{ width: 260 }}
              placeholder="Search code or visitor name..."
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
                <th>Visitor Name</th>
                <th>Nat.</th>
                <th>Pass Status</th>
                <th>Chain Anchor</th>
                <th>GPS Opt-In</th>
                <th>Kiosk Controls</th>
              </tr>
            </thead>
            <tbody>
              {tourists.map((t) => (
                <tr key={t.touristCode}>
                  <td><code>{t.touristCode}</code></td>
                  <td style={{ fontWeight: 600 }}>{t.fullName}</td>
                  <td className="mono">{t.nationality}</td>
                  <td><StatusBadge status={t.status} /></td>
                  <td><StatusBadge status={t.chainSyncStatus} /></td>
                  <td>{t.trackingConsent ? 'Opted-In' : 'Paused'}</td>
                  <td style={{ display: 'flex', gap: '0.35rem', flexWrap: 'wrap' }}>
                    <button type="button" className="btn btn-outline" style={{ padding: '0.28rem 0.6rem', fontSize: '0.78rem' }} onClick={() => setIssuedPass(t)}>
                      Inspect Pass
                    </button>
                    {t.status === 'ACTIVE' ? (
                      <>
                        <button type="button" className="btn btn-danger" style={{ padding: '0.28rem 0.6rem', fontSize: '0.78rem' }} onClick={() => handleStatusChange(t.touristCode, 'LOST')}>
                          Mark Lost
                        </button>
                        <button type="button" className="btn btn-outline" style={{ padding: '0.28rem 0.6rem', fontSize: '0.78rem' }} onClick={() => handleStatusChange(t.touristCode, 'REVOKED')}>
                          Revoke
                        </button>
                      </>
                    ) : (
                      <button type="button" className="btn btn-outline" style={{ padding: '0.28rem 0.6rem', fontSize: '0.78rem' }} onClick={() => handleStatusChange(t.touristCode, 'ACTIVE')}>
                        Reinstate
                      </button>
                    )}
                  </td>
                </tr>
              ))}
              {tourists.length === 0 && (
                <tr>
                  <td colSpan={7} style={{ textAlign: 'center', color: 'var(--muted)' }}>
                    No Digital Tourist Passes issued yet.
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
