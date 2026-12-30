import React, { useCallback, useEffect, useState } from 'react';
import { fetchOperatorPayoutDashboard } from '../../api/revenueApi';
import StatusBadge from '../../components/StatusBadge';
import { formatInrFromPaise } from '../../utils/moneyAndProjection';

export default function OperatorPayoutsPage() {
  const [dashboard, setDashboard] = useState(null);
  const [error, setError] = useState('');

  const loadPayouts = useCallback(async () => {
    setError('');
    try {
      const data = await fetchOperatorPayoutDashboard();
      setDashboard(data);
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'Failed to load operator escrow payouts');
    }
  }, []);

  useEffect(() => {
    loadPayouts();
  }, [loadPayouts]);

  const settlements = dashboard?.settlements || [];

  return (
    <div className="page-shell">
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '0.75rem', marginBottom: '1rem' }}>
        <div>
          <h2 style={{ margin: 0 }}>Operator Escrow Settlements &amp; Net Payouts</h2>
          <span style={{ color: 'var(--muted)', fontSize: '0.88rem' }}>
            Escrow releases automatically upon Verified QR Check-In (`P8`), 6-Digit Bike OTP (`P4`), or Completed Corridor Cab Trip — and freezes (`ON_HOLD_SAFETY`) on SOS (`P15`).
          </span>
        </div>
        <button type="button" className="btn btn-outline" onClick={loadPayouts}>
          Refresh Payouts
        </button>
      </div>

      {error && (
        <div className="badge badge-danger" style={{ padding: '0.6rem 0.9rem', marginBottom: '1rem' }}>
          {error}
        </div>
      )}

      <div className="grid-3" style={{ marginBottom: '1.25rem' }}>
        <div className="kpi-card">
          <div className="kpi-label">Pending in SAFAR Escrow</div>
          <div className="kpi-value" style={{ color: 'var(--warn)' }}>
            {formatInrFromPaise(dashboard?.escrowHeldNetPaise || 0)}
          </div>
          <div style={{ fontSize: '0.78rem', color: 'var(--muted)', marginTop: '0.25rem' }}>
            Awaiting guest check-in / OTP / trip completion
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
          <div className="kpi-label">Frozen on Safety Incident Hold</div>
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
                <th>Invoice</th>
                <th>Booking Code</th>
                <th>Category</th>
                <th>Gross Paid</th>
                <th>SAFAR Comm.</th>
                <th>GST + TCS</th>
                <th>My Net Payout</th>
                <th>Status</th>
                <th>Escrow / Hold Note</th>
              </tr>
            </thead>
            <tbody>
              {settlements.map((s) => (
                <tr key={s.id}>
                  <td><code>{s.invoiceNo}</code></td>
                  <td><code>{s.bookingCode || '—'}</code></td>
                  <td>{s.category || '—'}</td>
                  <td>{formatInrFromPaise(s.grossPaise)}</td>
                  <td>{formatInrFromPaise(s.safarCommissionPaise)}</td>
                  <td>{formatInrFromPaise(s.gstPaise + s.tcsPaise)}</td>
                  <td style={{ fontWeight: 800, color: 'var(--ok)' }}>{formatInrFromPaise(s.operatorNetPaise)}</td>
                  <td><StatusBadge status={s.status} /></td>
                  <td style={{ fontSize: '0.8rem', color: 'var(--muted)' }}>{s.holdReason || 'Held in escrow'}</td>
                </tr>
              ))}
              {settlements.length === 0 && (
                <tr>
                  <td colSpan={9} style={{ textAlign: 'center', color: 'var(--muted)' }}>
                    No captured booking settlements for your operator organization yet.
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
