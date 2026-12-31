import React, { useCallback, useEffect, useState } from 'react';
import { fetchOperatorPayoutDashboard } from '../../api/revenueApi';
import { useAuth } from '../../auth/AuthContext';
import StatusBadge from '../../components/StatusBadge';
import { emitToast } from '../../components/ToastHost';
import { formatInrFromPaise } from '../../utils/moneyAndProjection';

const PAYOUT_RULE_COPY = {
  HOTEL: {
    eyebrow: 'HOMESTAY & GUIDED TOUR ESCROW LEDGER · RULE P8',
    ruleText:
      'Homestay (12% comm.) and Guided Tour (15% comm.) bookings release automatically when you scan the guest’s signed SAFAR QR at check-in.',
  },
  CAB: {
    eyebrow: 'CORRIDOR CAB ESCROW LEDGER · POSTGIS COMPLETION GATE',
    ruleText:
      'Corridor Cab (10% comm.) bookings remain in SAFAR escrow during transit and release automatically when the monitored hill-corridor trip is marked COMPLETED.',
  },
  BIKE: {
    eyebrow: 'ADVENTURE BIKE ESCROW LEDGER · DUAL-FACTOR OTP GATE P4',
    ruleText:
      'Bike Rental (12% comm.) bookings remain locked after Step-1 QR verification and release only when the rider confirms their 6-digit inspection OTP.',
  },
};

export default function OperatorPayoutsPage() {
  const { persona, workspace } = useAuth();
  const [dashboard, setDashboard] = useState(null);
  const [error, setError] = useState('');

  const ruleCopy = PAYOUT_RULE_COPY[persona] || PAYOUT_RULE_COPY.HOTEL;

  const loadPayouts = useCallback(async (notify = false) => {
    setError('');
    try {
      const data = await fetchOperatorPayoutDashboard();
      setDashboard(data);
      if (notify) emitToast('Refreshed operator escrow settlement ledger.');
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'Failed to load operator escrow payouts');
    }
  }, []);

  useEffect(() => {
    loadPayouts(false);
  }, [loadPayouts]);

  const settlements = dashboard?.settlements || [];

  return (
    <div className="page-shell">
      <div className="workspace-hero">
        <div>
          <div className="eyebrow">{ruleCopy.eyebrow}</div>
          <h2 style={{ margin: 0 }}>
            {workspace?.organization?.orgName || 'Operator'} — Escrow Settlements &amp; Net Payouts
          </h2>
          <div style={{ color: 'var(--muted)', fontSize: '0.88rem', marginTop: '0.2rem', maxWidth: 820 }}>
            {ruleCopy.ruleText} Active SOS or Dual-PIN Coercion incidents immediately freeze pending payouts (`ON_HOLD_SAFETY` / `P15`).
          </div>
        </div>
        <div style={{ display: 'flex', flexDirection: 'column', alignItems: 'flex-end', gap: '0.4rem' }}>
          {workspace?.organization?.gstin && (
            <span className="badge badge-neutral">GSTIN {workspace.organization.gstin}</span>
          )}
          <button type="button" className="btn btn-outline" onClick={() => loadPayouts(true)}>
            Refresh Payouts
          </button>
        </div>
      </div>

      {error && (
        <div className="badge badge-danger" style={{ padding: '0.6rem 0.9rem', marginBottom: '1rem' }}>
          {error}
        </div>
      )}

      <div className="grid-3" style={{ marginBottom: '1.25rem' }}>
        <div className="kpi-card">
          <div className="kpi-label">Held in SAFAR Escrow</div>
          <div className="kpi-value" style={{ color: 'var(--warn)' }}>
            {formatInrFromPaise(dashboard?.escrowHeldNetPaise || 0)}
          </div>
          <div style={{ fontSize: '0.78rem', color: 'var(--muted)', marginTop: '0.25rem' }}>
            Awaiting verification / OTP / trip completion
          </div>
        </div>
        <div className="kpi-card">
          <div className="kpi-label">Released Net Payouts</div>
          <div className="kpi-value" style={{ color: 'var(--ok)' }}>
            {formatInrFromPaise(dashboard?.releasedNetPaise || 0)}
          </div>
          <div style={{ fontSize: '0.78rem', color: 'var(--muted)', marginTop: '0.25rem' }}>
            Net of SAFAR commission, 18% GST &amp; 0.5% TCS
          </div>
        </div>
        <div className="kpi-card">
          <div className="kpi-label">Frozen on Safety Incident Hold (`P15`)</div>
          <div className="kpi-value" style={{ color: 'var(--danger)' }}>
            {formatInrFromPaise(dashboard?.onHoldSafetyNetPaise || 0)}
          </div>
          <div style={{ fontSize: '0.78rem', color: 'var(--muted)', marginTop: '0.25rem' }}>
            Held pending Police Command resolution
          </div>
        </div>
      </div>

      <div className="card">
        <h3 style={{ marginTop: 0 }}>Itemized Booking Settlements ({settlements.length})</h3>
        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th>Tax Invoice</th>
                <th>Booking Code</th>
                <th>Category</th>
                <th>Gross Paid</th>
                <th>SAFAR Comm.</th>
                <th>GST + TCS</th>
                <th>Net Payout</th>
                <th>Escrow Status</th>
                <th>Gate / Hold Note</th>
              </tr>
            </thead>
            <tbody>
              {settlements.map((s) => (
                <tr key={s.id}>
                  <td><code>{s.invoiceNo}</code></td>
                  <td><code>{s.bookingCode || '—'}</code></td>
                  <td className="mono">{s.category || '—'}</td>
                  <td className="mono">{formatInrFromPaise(s.grossPaise)}</td>
                  <td className="mono">{formatInrFromPaise(s.safarCommissionPaise)}</td>
                  <td className="mono">{formatInrFromPaise(s.gstPaise + s.tcsPaise)}</td>
                  <td className="mono" style={{ fontWeight: 800, color: 'var(--ok)' }}>
                    {formatInrFromPaise(s.operatorNetPaise)}
                  </td>
                  <td><StatusBadge status={s.status} /></td>
                  <td style={{ fontSize: '0.8rem', color: 'var(--muted)' }}>
                    {s.holdReason || 'Held in SAFAR escrow'}
                  </td>
                </tr>
              ))}
              {settlements.length === 0 && (
                <tr>
                  <td colSpan={9} style={{ textAlign: 'center', color: 'var(--muted)' }}>
                    No captured booking settlements for your establishment yet.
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
