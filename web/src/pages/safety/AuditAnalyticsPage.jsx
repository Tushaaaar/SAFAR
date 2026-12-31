import React, { useCallback, useEffect, useState } from 'react';
import {
  assessTouristAnomaly,
  fetchAuditTouristDirectory,
  verifyBlockchainTourist,
} from '../../api/auditApi';
import BlockchainBadge from '../../components/BlockchainBadge';
import SafetyScoreWidget from '../../components/SafetyScoreWidget';
import StatusBadge from '../../components/StatusBadge';
import { emitToast } from '../../components/ToastHost';

export default function AuditAnalyticsPage() {
  const [touristCode, setTouristCode] = useState('SAFAR-2026-0001');
  const [directory, setDirectory] = useState([]);
  const [audit, setAudit] = useState(null);
  const [assessment, setAssessment] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  const runVerification = useCallback(async (codeToVerify, notify = false) => {
    const clean = String(codeToVerify || '').trim();
    if (!clean) return;
    setError('');
    setLoading(true);
    try {
      const [chainRes, anomalyRes] = await Promise.all([
        verifyBlockchainTourist(clean),
        assessTouristAnomaly(clean),
      ]);
      setAudit(chainRes);
      setAssessment(anomalyRes);
      if (notify) {
        if (chainRes.tamperDetected || !chainRes.onChainMatch) {
          emitToast(`TAMPER DETECTED on ${clean}: DB row hash diverges from TouristIdRegistry!`, 'danger');
        } else {
          emitToast(`Verified ${clean}: PostgreSQL row matches on-chain hash (Safety Score ${anomalyRes.safetyScore}/100).`);
        }
      }
    } catch (err) {
      const msg = err?.response?.data?.message || err?.message || 'Audit verification failed';
      setError(msg);
      if (notify) emitToast(msg, 'danger');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchAuditTouristDirectory()
      .then((rows) => setDirectory(Array.isArray(rows) ? rows : []))
      .catch(() => {});
    runVerification('SAFAR-2026-0001', false);
  }, [runVerification]);

  const handleSubmit = (e) => {
    e.preventDefault();
    runVerification(touristCode, true);
  };

  return (
    <div className="page-shell">
      <div className="workspace-hero">
        <div>
          <div className="eyebrow">CRYPTOGRAPHIC INTEGRITY &amp; CORRIDOR RISK ENGINE · PROOF P16</div>
          <h2 style={{ margin: 0 }}>Blockchain Tamper Audit &amp; AI Corridor Safety Analytics</h2>
          <div style={{ color: 'var(--muted)', fontSize: '0.88rem', marginTop: '0.2rem' }}>
            Recomputes live PostgreSQL SHA-256 record digest against Solidity 0.8.36 <code>TouristIdRegistry.sol</code> and evaluates real-time 0–100 Tourist Safety Score.
          </div>
        </div>
        <form onSubmit={handleSubmit} style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
          <input
            className="input mono"
            style={{ width: 220 }}
            value={touristCode}
            onChange={(e) => setTouristCode(e.target.value)}
            placeholder="SAFAR-2026-0001"
            required
          />
          <button type="submit" className="btn" disabled={loading}>
            {loading ? 'Verifying...' : 'Run Live Audit'}
          </button>
        </form>
      </div>

      {error && (
        <div className="badge badge-danger" style={{ padding: '0.6rem 0.9rem', marginBottom: '1rem' }}>
          {error}
        </div>
      )}

      <div className="grid-2">
        <BlockchainBadge audit={audit} />
        <SafetyScoreWidget assessment={assessment} />
      </div>

      <div className="card" style={{ marginTop: '1.25rem' }}>
        <div className="eyebrow">PROOF P16 · INSIDER SQL TAMPER VERIFICATION ARCHITECTURE</div>
        <div style={{ fontSize: '0.86rem', color: 'var(--muted)' }}>
          Every issued Digital Tourist Pass anchors only a Zero-PII <code>bytes32</code> digest (`SHA-256(touristCode | fullName | nationality | docBlindIndex | status)`) on Hardhat EVM (`127.0.0.1:8545`). Any unauthorized direct SQL edit to <code>tourist_profiles</code> flips the card above to <strong>HASH MISMATCH RED</strong> and applies an automatic <strong>-40 pt</strong> cryptographic tamper penalty.
        </div>
      </div>

      <div className="card" style={{ marginTop: '1.25rem' }}>
        <h3 style={{ marginTop: 0 }}>Issued Tourist Passes — 1-Click On-Chain Verification ({directory.length})</h3>
        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th>Visitor Pass Code</th>
                <th>Verified Holder</th>
                <th>Pass Status</th>
                <th>Blockchain Outbox</th>
                <th>Integrity Check</th>
              </tr>
            </thead>
            <tbody>
              {directory.map((row) => (
                <tr key={row.touristCode}>
                  <td><code>{row.touristCode}</code></td>
                  <td><strong>{row.fullName}</strong></td>
                  <td><StatusBadge status={row.status} /></td>
                  <td><StatusBadge status={row.chainSyncStatus} /></td>
                  <td>
                    <button
                      type="button"
                      className="btn btn-outline"
                      style={{ padding: '0.28rem 0.65rem', fontSize: '0.78rem' }}
                      onClick={() => {
                        setTouristCode(row.touristCode);
                        runVerification(row.touristCode, true);
                      }}
                    >
                      Verify On-Chain
                    </button>
                  </td>
                </tr>
              ))}
              {directory.length === 0 && (
                <tr>
                  <td colSpan={5} style={{ textAlign: 'center', color: 'var(--muted)' }}>
                    Enter a Tourist Code above to run live blockchain &amp; AI verification.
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
