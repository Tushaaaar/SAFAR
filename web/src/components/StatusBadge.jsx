import React from 'react';

const TONE_BY_STATUS = {
  VALID: 'green',
  ACTIVE: 'green',
  SAFE: 'green',
  LIVE: 'green',
  ANCHORED: 'green',
  VERIFIED: 'green',
  PENDING: 'amber',
  OTP_PENDING: 'amber',
  DEADLINE: 'amber',
  WARNING: 'amber',
  RECONNECTING: 'amber',
  ROUTE_DEVIATION: 'amber',
  SIGNAL_LOSS: 'amber',
  BLOCKED: 'red',
  REVOKED: 'red',
  LOST: 'red',
  EXPIRED: 'red',
  NOT_FOUND: 'red',
  INVALID_SIGNATURE: 'red',
  TAMPER: 'red',
  SOS: 'red',
  SILENT_DISTRESS: 'red',
};

export default function StatusBadge({ status = 'INFO', label }) {
  const normalized = String(status || 'INFO').toUpperCase();
  const tone = TONE_BY_STATUS[normalized] || 'navy';
  const displayText = label || normalized.replace(/_/g, ' ');

  return (
    <span className={`safar-badge safar-badge--${tone}`} data-status={normalized}>
      <span className="safar-badge-dot" aria-hidden="true" />
      {displayText}
    </span>
  );
}
