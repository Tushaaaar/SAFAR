import React, { useCallback, useEffect, useState } from 'react';
import {
  fetchBookingInvoice,
  fetchRevenueLedger,
  fetchRevenueSettlements,
  fetchRevenueSummary,
} from '../../api/revenueApi';
import StatusBadge from '../../components/StatusBadge';
import {
  computeRevenueProjection,
  formatInrFromPaise,
  formatInrWhole,
} from '../../utils/moneyAndProjection';

export default function RevenueDashboardPage() {
  const [summary, setSummary] = useState(null);
  const [settlements, setSettlements] = useState([]);
  const [ledger, setLedger] = useState([]);
  const [invoice, setInvoice] = useState(null);
  const [monthlyTourists, setMonthlyTourists] = useState(15000);
  const [avgSpendInr, setAvgSpendInr] = useState(4000);
  const [avgCommissionPct, setAvgCommissionPct] = useState(12);
  const [error, setError] = useState('');

  const loadAll = useCallback(async () => {
    setError('');
    try {
      const [sumData, setRows, ledRows] = await Promise.all([
        fetchRevenueSummary(),
        fetchRevenueSettlements(),
        fetchRevenueLedger(),
      ]);
      setSummary(sumData);
      setSettlements(Array.isArray(setRows) ? setRows : []);
      setLedger(Array.isArray(ledRows) ? ledRows : []);
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'Failed to load revenue ledger');
    }
  }, []);

  useEffect(() => {
    loadAll();
  }, [loadAll]);

  const handleOpenInvoice = async (bookingId) => {
    setError('');
    try {
      const inv = await fetchBookingInvoice(bookingId);
      setInvoice(inv);
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'Could not load GST tax invoice');
    }
  };

  const projection = computeRevenueProjection({
    monthlyTourists,
    avgSpendInr,
    avgCommissionPct,
  });

  return (
    <div className="page-shell">
      <div className="no-print" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '0.75rem', marginBottom: '1rem' }}>
        <div>
          <h2 style={{ margin: 0 }}>SAFAR Commission Revenue, Escrow Settlements &amp; Double-Entry Ledger</h2>
          <span style={{ color: 'var(--muted)', fontSize: '0.88rem' }}>
            4-Account Append-Only PostgreSQL Ledger (`P7` / `P13`) · Safety-Gated Escrow Holds (`P15`) · Printable GST Invoices
          </span>
        </div>
        <div style={{ display: 'flex', gap: '0.55rem', alignItems: 'center' }}>
          {summary && (
            <StatusBadge
              status={summary.ledgerBalanced ? 'VALID' : 'TAMPERED'}
              label={summary.ledgerBalanced ? 'LEDGER BALANCED (DEBIT == CREDIT)' : 'IMBALANCED'}
            />
          )}
          <button type="button" className="btn btn-outline" onClick={loadAll}>
            Refresh Ledger
          </button>
        </div>
      </div>

      {error && (
        <div className="badge badge-danger no-print" style={{ padding: '0.6rem 0.9rem', marginBottom: '1rem' }}>
          {error}
        </div>
      )}

      {invoice && (
        <div className="card print-sheet" style={{ marginBottom: '1.25rem', border: '2px solid var(--brand)' }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', borderBottom: '2px solid var(--text)', paddingBottom: '0.75rem', marginBottom: '0.9rem', flexWrap: 'wrap', gap: '0.6rem' }}>
            <div>
              <div style={{ fontSize: '0.76rem', fontWeight: 700, color: 'var(--muted)' }}>
                SAFAR TOURISM MARKETPLACE · TAX INVOICE &amp; ESCROW STATEMENT
              </div>
              <h3 style={{ margin: '0.2rem 0 0' }}>Invoice #{invoice.invoiceNo}</h3>
            </div>
            <div className="no-print" style={{ display: 'flex', gap: '0.5rem' }}>
              <button type="button" className="btn" onClick={() => window.print()}>
                Print GST Invoice
              </button>
              <button type="button" className="btn btn-outline" onClick={() => setInvoice(null)}>
                Close
              </button>
            </div>
          </div>

          <div className="grid-2" style={{ fontSize: '0.9rem' }}>
            <div style={{ display: 'grid', gap: '0.35rem' }}>
              <div><strong>Platform GSTIN:</strong> <code>{invoice.platformGstin}</code></div>
              <div><strong>Booking Reference:</strong> <code>{invoice.bookingCode || invoice.bookingId}</code></div>
              <div><strong>Service Category:</strong> {invoice.category || '—'}</div>
              <div><strong>Settlement Status:</strong> <StatusBadge status={invoice.settlementStatus} /></div>
            </div>
            <div style={{ background: 'var(--surface-alt)', padding: '0.85rem', borderRadius: '0.55rem', display: 'grid', gap: '0.35rem' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                <span>Gross Tourist Payment:</span>
                <strong>{formatInrFromPaise(invoice.grossPaise)}</strong>
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                <span>SAFAR Platform Commission:</span>
                <span>{formatInrFromPaise(invoice.safarCommissionPaise)}</span>
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                <span>18% GST on Commission:</span>
                <span>{formatInrFromPaise(invoice.gstPaise)}</span>
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                <span>0.5% E-Commerce TCS:</span>
                <span>{formatInrFromPaise(invoice.tcsPaise)}</span>
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between', borderTop: '1px solid var(--border)', paddingTop: '0.35rem' }}>
                <span>Net Operator Escrow Payout:</span>
                <strong style={{ color: 'var(--ok)' }}>{formatInrFromPaise(invoice.operatorNetPaise)}</strong>
              </div>
            </div>
          </div>
        </div>
      )}

      <div className="no-print">
        {summary && (
          <div className="grid-4" style={{ marginBottom: '1.25rem' }}>
            <div className="kpi-card">
              <div className="kpi-label">Verified GMV Captured</div>
              <div className="kpi-value">{formatInrFromPaise(summary.totalGmvPaise)}</div>
              <div style={{ fontSize: '0.78rem', color: 'var(--muted)', marginTop: '0.25rem' }}>
                {summary.settlementCount} Verified Bookings
              </div>
            </div>
            <div className="kpi-card">
              <div className="kpi-label">SAFAR Net Commission</div>
              <div className="kpi-value" style={{ color: 'var(--brand)' }}>
                {formatInrFromPaise(summary.totalSafarCommissionPaise)}
              </div>
              <div style={{ fontSize: '0.78rem', color: 'var(--muted)', marginTop: '0.25rem' }}>
                GST {formatInrFromPaise(summary.totalGstPaise)} · TCS {formatInrFromPaise(summary.totalTcsPaise)}
              </div>
            </div>
            <div className="kpi-card">
              <div className="kpi-label">Operator Payouts Released</div>
              <div className="kpi-value" style={{ color: 'var(--ok)' }}>
                {formatInrFromPaise(summary.releasedOperatorNetPaise)}
              </div>
              <div style={{ fontSize: '0.78rem', color: 'var(--muted)', marginTop: '0.25rem' }}>
                In Escrow: {formatInrFromPaise(summary.escrowHeldNetPaise)}
              </div>
            </div>
            <div className="kpi-card">
              <div className="kpi-label">Frozen on Safety Hold (`P15`)</div>
              <div className="kpi-value" style={{ color: 'var(--danger)' }}>
                {formatInrFromPaise(summary.onHoldSafetyNetPaise)}
              </div>
              <div style={{ fontSize: '0.78rem', color: 'var(--muted)', marginTop: '0.25rem' }}>
                Auto-frozen on SOS / Distress
              </div>
            </div>
          </div>
        )}

        <div className="card" style={{ marginBottom: '1.25rem' }}>
          <h3 style={{ marginTop: 0 }}>Escrow Settlements &amp; Safety Holds</h3>
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th>Invoice</th>
                  <th>Booking</th>
                  <th>Category</th>
                  <th>Gross</th>
                  <th>SAFAR Comm.</th>
                  <th>GST + TCS</th>
                  <th>Operator Net</th>
                  <th>Status</th>
                  <th>Reason / Note</th>
                  <th>Invoice</th>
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
                    <td style={{ fontWeight: 700 }}>{formatInrFromPaise(s.operatorNetPaise)}</td>
                    <td><StatusBadge status={s.status} /></td>
                    <td style={{ fontSize: '0.8rem', color: 'var(--muted)' }}>{s.holdReason || 'Awaiting QR/OTP/Trip'}</td>
                    <td>
                      <button
                        type="button"
                        className="btn btn-outline"
                        style={{ padding: '0.25rem 0.55rem', fontSize: '0.76rem' }}
                        onClick={() => handleOpenInvoice(s.bookingId)}
                      >
                        GST Invoice
                      </button>
                    </td>
                  </tr>
                ))}
                {settlements.length === 0 && (
                  <tr>
                    <td colSpan={10} style={{ textAlign: 'center', color: 'var(--muted)' }}>No settlements posted yet.</td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
        </div>

        <div className="grid-2">
          <div className="card">
            <h3 style={{ marginTop: 0 }}>Append-Only Double-Entry Ledger (`ledger_entries`)</h3>
            {summary && (
              <div style={{ fontSize: '0.83rem', color: 'var(--muted)', marginBottom: '0.65rem' }}>
                Total Debits: <strong>{formatInrFromPaise(summary.totalDebitPaise)}</strong> · Total Credits:{' '}
                <strong>{formatInrFromPaise(summary.totalCreditPaise)}</strong>
              </div>
            )}
            <div className="table-wrap" style={{ maxHeight: 340, overflowY: 'auto' }}>
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Account</th>
                    <th>Debit</th>
                    <th>Credit</th>
                    <th>Note</th>
                  </tr>
                </thead>
                <tbody>
                  {ledger.map((row) => (
                    <tr key={row.id}>
                      <td><code>{row.accountCode}</code></td>
                      <td>{row.debitPaise > 0 ? formatInrFromPaise(row.debitPaise) : '—'}</td>
                      <td>{row.creditPaise > 0 ? formatInrFromPaise(row.creditPaise) : '—'}</td>
                      <td style={{ fontSize: '0.78rem', color: 'var(--muted)' }}>{row.note}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>

          <div className="card">
            <h3 style={{ marginTop: 0 }}>Statewide Self-Funding Revenue Projection Model</h3>
            <p style={{ color: 'var(--muted)', fontSize: '0.85rem', marginTop: 0 }}>
              Interactive fiscal sustainability estimator showing how marketplace commissions fund 24x7 tourist police &amp; highway corridor safety infrastructure.
            </p>

            <div style={{ display: 'grid', gap: '0.8rem' }}>
              <div>
                <label className="label">
                  Monthly Verified Tourists: <strong>{Number(monthlyTourists).toLocaleString('en-IN')}</strong>
                </label>
                <input
                  type="range"
                  min={1000}
                  max={100000}
                  step={1000}
                  style={{ width: '100%' }}
                  value={monthlyTourists}
                  onChange={(e) => setMonthlyTourists(Number(e.target.value))}
                />
              </div>

              <div>
                <label className="label">
                  Avg Verified Marketplace Spend / Tourist: <strong>{formatInrWhole(avgSpendInr)}</strong>
                </label>
                <input
                  type="range"
                  min={1000}
                  max={15000}
                  step={500}
                  style={{ width: '100%' }}
                  value={avgSpendInr}
                  onChange={(e) => setAvgSpendInr(Number(e.target.value))}
                />
              </div>

              <div>
                <label className="label">
                  Blended SAFAR Commission Rate: <strong>{avgCommissionPct}%</strong>
                </label>
                <input
                  type="range"
                  min={8}
                  max={18}
                  step={1}
                  style={{ width: '100%' }}
                  value={avgCommissionPct}
                  onChange={(e) => setAvgCommissionPct(Number(e.target.value))}
                />
              </div>

              <div style={{ background: 'var(--surface-alt)', borderRadius: '0.6rem', padding: '0.9rem', display: 'grid', gap: '0.4rem', fontSize: '0.88rem' }}>
                <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                  <span>Projected Monthly Verified GMV:</span>
                  <strong>{formatInrWhole(projection.monthlyGmvInr)}</strong>
                </div>
                <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                  <span>Monthly SAFAR Safety Fund Commission:</span>
                  <strong style={{ color: 'var(--brand)' }}>{formatInrWhole(projection.monthlySafarCommissionInr)}</strong>
                </div>
                <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                  <span>Annual SAFAR Safety Fund Revenue:</span>
                  <strong style={{ color: 'var(--ok)' }}>{formatInrWhole(projection.annualSafarCommissionInr)}</strong>
                </div>
                <div style={{ display: 'flex', justifyContent: 'space-between', color: 'var(--muted)' }}>
                  <span>Monthly Statutory GST (18%) + TCS (0.5%):</span>
                  <span>{formatInrWhole(projection.monthlyGstInr + projection.monthlyTcsInr)}</span>
                </div>
                <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                  <span>Monthly Local Operator Net Earnings:</span>
                  <strong>{formatInrWhole(projection.monthlyOperatorNetInr)}</strong>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
