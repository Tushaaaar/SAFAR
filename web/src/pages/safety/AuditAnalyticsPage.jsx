import React, { useCallback, useEffect, useState } from 'react';
import {
  assessTouristAnomaly,
  fetchAuditTouristDirectory,
  verifyBlockchainTourist,
} from '../../api/auditApi';
import BlockchainBadge from '../../components/BlockchainBadge';
import SafetyScoreWidget from '../../components/SafetyScoreWidget';
import StatusBadge from '../../components/StatusBadge';

export default function AuditAnalyticsPage() {
  const [touristCode, setTouristCode] = useState('SAFAR-2026-0001');
  const [directory, setDirectory] = useState([]);
  const [audit, setAudit] = useState(null);
  const [assessment, setAssessment] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  const runVerification = useCallback(async (codeToVerify) => {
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
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'Audit verification failed');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchAuditTouristDirectory()
      .then((rows) => setDirectory(Array.isArray(rows) ? rows : []))
      .catch(() => {});
    runVerification('SAFAR-2026-0001');
  }, [runVerification]);

  const handleSubmit = (e) => {
    e.preventDefault();
    runVerification(touristCode);
  };

  return (
    <div className="page-shell">
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '0.75rem', marginBottom: '1rem' }}>
        <div>
          <h2 style={{ margin: 0 }}>Blockchain Tamper Audit &amp; AI Corridor Safety Analytics</h2>
          <span style={{ color: 'var(--muted)', fontSize: '0.88rem' }}>
            Live Row Hash Re-Computation Against Solidity 0.8.36 `TouristIdRegistry` (`P16`) + Dynamic Rule Anomaly Engine
          </span>
        </div>
        <form onSubmit={handleSubmit} style={{ display: 'flex', gap: '0.5rem' }}>
          <input
            className="input"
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
        <h3 style={{ marginTop: 0 }}>Quick-Select Issued Tourist IDs for Integrity Check</h3>
        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th>Tourist Code</th>
                <th>Name</th>
                <th>Status</th>
                <th>Chain Outbox</th>
                <th>Audit</th>
              </tr>
            </thead>
            <tbody>
              {directory.map((row) => (
                <tr key={row.touristCode}>
                  <td><code>{row.touristCode}</code></td>
                  <td>{row.fullName}</td>
                  <td><StatusBadge status={row.status} /></td>
                  <td><StatusBadge status={row.chainSyncStatus} /></td>
                  <td>
                    <button
                      type="button"
                      className="btn btn-outline"
                      style={{ padding: '0.28rem 0.6rem', fontSize: '0.78rem' }}
                      onClick={() => {
                        setTouristCode(row.touristCode);
                        runVerification(row.touristCode);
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
