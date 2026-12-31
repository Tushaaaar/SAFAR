import React from 'react';

const OK_STATES = new Set([
  'ACTIVE',
  'VALID',
  'VERIFIED',
  'RELEASED',
  'ANCHORED',
  'LIVE',
  'CONFIRMED',
  'CHECKED_IN',
  'COMPLETED',
]);
const DANGER_STATES = new Set([
  'REVOKED',
  'LOST',
  'EXPIRED',
  'INVALID',
  'ON_HOLD_SAFETY',
  'TAMPERED',
  'FAILED',
  'SOS_POLICE',
  'SOS_AMBULANCE',
  'SILENT_DISTRESS',
  'PIN_LOCKOUT_ALERT',
]);
const WARN_STATES = new Set([
  'PENDING',
  'ESCROW_HELD',
  'RECONNECTING',
  'ROUTE_DEVIATION',
  'SIGNAL_LOSS',
  'RISK_ZONE',
  'CALLING',
  'DISPATCHED',
]);

export default function StatusBadge({ status, label }) {
  const key = String(status || '').toUpperCase();
  let cls = 'badge badge-neutral';
  if (OK_STATES.has(key)) cls = 'badge badge-ok';
  else if (DANGER_STATES.has(key)) cls = 'badge badge-danger';
  else if (WARN_STATES.has(key)) cls = 'badge badge-warn';

  return <span className={cls}>{label ?? status ?? 'UNKNOWN'}</span>;
}
