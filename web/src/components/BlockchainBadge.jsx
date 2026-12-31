import React from 'react';
import StatusBadge from './StatusBadge';

export default function BlockchainBadge({ audit }) {
  if (!audit) {
    return (
      <div className="card">
        <div className="eyebrow">ZERO-PII ON-CHAIN REGISTRY · PROOF P16</div>
        <h3 style={{ marginTop: 0 }}>Blockchain Tamper Audit</h3>
        <p style={{ color: 'var(--muted)' }}>
          Select or enter a Tourist Code to recompute its live PostgreSQL SHA-256 record hash and compare against the on-chain <code>TouristIdRegistry.sol</code> digest.
        </p>
      </div>
    );
  }

  const isClean = !audit.tamperDetected && audit.onChainMatch;

  return (
    <div
      className="card"
      style={{
        border: `2px solid ${isClean ? 'var(--ok)' : 'var(--danger)'}`,
        background: isClean ? 'var(--ok-bg)' : 'var(--danger-bg)',
      }}
    >
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '0.6rem', marginBottom: '0.85rem' }}>
        <div>
          <div className="eyebrow" style={{ color: isClean ? 'var(--ok)' : 'var(--danger)' }}>
            ZERO-PII ON-CHAIN INTEGRITY AUDIT ({audit.mode || 'CHAIN'})
          </div>
          <h3 style={{ margin: '0.15rem 0 0' }}>
            {isClean ? 'ON-CHAIN RECORD VERIFIED' : 'CRITICAL DATABASE TAMPER DETECTED'}
          </h3>
        </div>
        <StatusBadge
          status={isClean ? 'ANCHORED' : 'TAMPERED'}
          label={isClean ? 'HASH MATCH GREEN' : 'HASH MISMATCH RED'}
        />
      </div>

      <div
        style={{
          background: 'var(--surface)',
          border: '1px solid var(--border)',
          borderRadius: '0.65rem',
          padding: '0.95rem',
          display: 'grid',
          gap: '0.55rem',
          fontSize: '0.84rem',
          wordBreak: 'break-all',
        }}
      >
        <div>
          <strong>Tourist:</strong> {audit.fullName} (<code>{audit.touristCode}</code>) · Status:{' '}
          <strong>{audit.status}</strong> {audit.revoked ? '(Revoked)' : ''}
        </div>
        <div>
          <span style={{ color: 'var(--muted)', fontSize: '0.76rem', fontWeight: 700 }}>LIVE RECOMPUTED ROW HASH</span>
          <br />
          <code>{audit.liveComputedHash}</code>
        </div>
        <div>
          <span style={{ color: 'var(--muted)', fontSize: '0.76rem', fontWeight: 700 }}>POSTGRESQL STORED HASH</span>
          <br />
          <code>{audit.dbStoredHash || '—'}</code>
        </div>
        <div>
          <span style={{ color: 'var(--muted)', fontSize: '0.76rem', fontWeight: 700 }}>IMMUTABLE ON-CHAIN HASH (`TouristIdRegistry`)</span>
          <br />
          <code>{audit.chainRecordHash || 'Not anchored yet'}</code>
        </div>
        {audit.txHash && (
          <div>
            <span style={{ color: 'var(--muted)', fontSize: '0.76rem', fontWeight: 700 }}>ANCHOR TX HASH</span>
            <br />
            <code>{audit.txHash}</code>
          </div>
        )}
      </div>
    </div>
  );
}
