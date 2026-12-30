import React from 'react';
import StatusBadge from './StatusBadge';

export default function BlockchainBadge({ audit }) {
  if (!audit) {
    return (
      <div className="card">
        <h3 style={{ marginTop: 0 }}>Blockchain Tamper Audit (`P16`)</h3>
        <p style={{ color: 'var(--muted)' }}>
          Select or enter a Tourist Code to recompute its live PostgreSQL SHA-256 record hash and compare against the on-chain `TouristIdRegistry.sol` digest.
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
          <div style={{ fontSize: '0.76rem', fontWeight: 700, color: 'var(--muted)' }}>
            ZERO-PII ON-CHAIN INTEGRITY AUDIT ({audit.mode || 'CHAIN'})
          </div>
          <h3 style={{ margin: '0.2rem 0 0' }}>
            {isClean ? 'ON-CHAIN RECORD VERIFIED' : 'CRITICAL DATABASE TAMPER DETECTED'}
          </h3>
        </div>
        <StatusBadge
          status={isClean ? 'ANCHORED' : 'TAMPERED'}
          label={isClean ? 'HASH MATCH GREEN' : 'HASH MISMATCH RED'}
        />
      </div>

      <div style={{ background: '#ffffff', borderRadius: '0.6rem', padding: '0.9rem', display: 'grid', gap: '0.5rem', fontSize: '0.85rem', wordBreak: 'break-all' }}>
        <div>
          <strong>Tourist:</strong> {audit.fullName} (<code>{audit.touristCode}</code>) · Status:{' '}
          <strong>{audit.status}</strong> {audit.revoked ? '(Revoked)' : ''}
        </div>
        <div>
          <strong>Live Recomputed Row Hash:</strong>
          <br />
          <code>{audit.liveComputedHash}</code>
        </div>
        <div>
          <strong>PostgreSQL Stored Hash:</strong>
          <br />
          <code>{audit.dbStoredHash || '—'}</code>
        </div>
        <div>
          <strong>Immutable On-Chain Hash (`TouristIdRegistry`):</strong>
          <br />
          <code>{audit.chainRecordHash || 'Not anchored yet'}</code>
        </div>
        {audit.txHash && (
          <div>
            <strong>Anchor Tx Hash:</strong> <code>{audit.txHash}</code>
          </div>
        )}
      </div>
    </div>
  );
}
