import React from 'react';
import StatusBadge from './StatusBadge';

export default function SafetyScoreWidget({ assessment }) {
  if (!assessment) {
    return (
      <div className="card">
        <h3 style={{ marginTop: 0 }}>AI Corridor Anomaly &amp; Safety Score</h3>
        <p style={{ color: 'var(--muted)' }}>
          Run an audit to evaluate live open incidents, tracking consent, and blockchain integrity into a 0–100 Safety Score.
        </p>
      </div>
    );
  }

  const score = Number(assessment.safetyScore ?? 0);
  const barColor =
    score >= 80 ? 'var(--ok)' : score >= 50 ? 'var(--warn)' : 'var(--danger)';
  const badgeKey =
    assessment.riskBand === 'SAFE'
      ? 'VALID'
      : assessment.riskBand === 'ELEVATED'
      ? 'PENDING'
      : 'TAMPERED';

  const factors = assessment.factors || {};
  const openIncidents = Array.isArray(factors.openIncidents) ? factors.openIncidents : [];

  return (
    <div className="card">
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.75rem' }}>
        <div>
          <div style={{ fontSize: '0.76rem', fontWeight: 700, color: 'var(--muted)' }}>
            ENGINE: {assessment.engine}
          </div>
          <h3 style={{ margin: '0.2rem 0 0' }}>Dynamic Tourist Safety Score</h3>
        </div>
        <StatusBadge status={badgeKey} label={`${assessment.riskBand} · ${score}/100`} />
      </div>

      <div style={{ display: 'flex', alignItems: 'baseline', gap: '0.5rem', marginBottom: '0.5rem' }}>
        <span style={{ fontSize: '2.4rem', fontWeight: 800, color: barColor }}>{score}</span>
        <span style={{ color: 'var(--muted)', fontSize: '0.9rem' }}>/ 100 Safety Index</span>
      </div>

      <div style={{ width: '100%', height: 12, background: 'var(--surface-alt)', borderRadius: 999, overflow: 'hidden', marginBottom: '1rem' }}>
        <div
          style={{
            width: `${Math.max(0, Math.min(100, score))}%`,
            height: '100%',
            background: barColor,
            transition: 'width 0.25s ease',
          }}
        />
      </div>

      <div style={{ background: 'var(--surface-alt)', borderRadius: '0.6rem', padding: '0.85rem', display: 'grid', gap: '0.4rem', fontSize: '0.86rem' }}>
        <div>
          <strong>Active Safety Incidents:</strong>{' '}
          {openIncidents.length > 0 ? openIncidents.join(', ') : 'None (Clear Corridor)'}
        </div>
        <div>
          <strong>Incident Risk Deduction:</strong> -{factors.incidentPenalty ?? 0} pts
        </div>
        <div>
          <strong>GPS Tracking Consent:</strong> {factors.trackingConsent ? 'Opted-In' : 'Paused (-10 pts)'}
        </div>
        <div>
          <strong>Cryptographic Identity Integrity:</strong>{' '}
          {factors.chainTampered ? 'TAMPER PENALTY (-40 pts)' : 'Verified Intact'}
        </div>
      </div>
    </div>
  );
}
