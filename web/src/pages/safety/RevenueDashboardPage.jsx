import React, { useCallback, useEffect, useState } from 'react';
import {
  fetchBookingInvoice,
  fetchRevenueLedger,
  fetchRevenueSettlements,
  fetchRevenueSummary,
} from '../../api/revenueApi';
import StatusBadge from '../../components/StatusBadge';
import { emitToast } from '../../components/ToastHost';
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

  const loadAll = useCallback(async (notify = false) => {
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
      if (notify) {
        emitToast('Synchronized double-entry ledger & escrow settlements.');
      }
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'Failed to load revenue ledger');
    }
  }, []);

  useEffect(() => {
    loadAll(false);
  }, [loadAll]);

  const handleOpenInvoice = async (bookingId) => {
    setError('');
    try {
      const inv = await fetchBookingInvoice(bookingId);
      setInvoice(inv);
      emitToast(`Loaded GST Tax Invoice #${inv.invoiceNo}.`);
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'Could not load GST tax invoice');
    }
  };

  const projection = computeRevenueProjection({
    monthlyTourists,
    avgSpendInr,
    avgCommissionPct,
  });

  const totalGmv = Math.max(1, Number(summary?.totalGmvPaise || 0));
  const commSharePct = summary ? Math.min(100, (summary.totalSafarCommissionPaise / totalGmv) * 100) : 0;
  const taxSharePct = summary
    ? Math.min(100, ((summary.totalGstPaise + summary.totalTcsPaise) / totalGmv) * 100)
    : 0;
  const operatorSharePct = summary
    ? Math.max(0, 100 - commSharePct - taxSharePct)
    : 0;

  return (
    <div className="page-shell">
      <div className="workspace-hero no-print">
        <div>
          <div className="eyebrow">MEGHALAYA TOURISM SAFETY FUND · 4-ACCOUNT DOUBLE-ENTRY LEDGER</div>
          <h2 style={{ margin: 0 }}>Commission Revenue, Safety-Gated Escrow &amp; Tax Ledger</h2>
          <div style={{ color: 'var(--muted)', fontSize: '0.88rem', marginTop: '0.2rem' }}>
            Immutable PostgreSQL <code>ledger_entries</code> (`P7` / `P13`) · Automatic SOS Escrow Freezes (`ON_HOLD_SAFETY` / `P15`) · Statutory GST &amp; TCS Invoices.
          </div>
        </div>
        <div style={{ display: 'flex', gap: '0.55rem', alignItems: 'center', flexWrap: 'wrap' }}>
          {summary && (
            <StatusBadge
              status={summary.ledgerBalanced ? 'VALID' : 'TAMPERED'}
              label={summary.ledgerBalanced ? 'LEDGER BALANCED (DEBIT == CREDIT)' : 'IMBALANCED'}
            />
          )}
          <button type="button" className="btn btn-outline" onClick={() => loadAll(true)}>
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
              <div className="mono" style={{ fontSize: '0.74rem', fontWeight: 700, color: 'var(--muted)' }}>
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
            <div style={{ display: 'grid', gap: '0.38rem' }}>
              <div><strong>Platform GSTIN:</strong> <code>{invoice.platformGstin}</code></div>
              <div><strong>Booking Reference:</strong> <code>{invoice.bookingCode || invoice.bookingId}</code></div>
              <div><strong>Service Category:</strong> <code>{invoice.category || '—'}</code></div>
              <div><strong>Settlement Status:</strong> <StatusBadge status={invoice.settlementStatus} /></div>
            </div>
            <div style={{ background: 'var(--surface-alt)', border: '1px solid var(--border)', padding: '0.9rem', borderRadius: '0.6rem', display: 'grid', gap: '0.38rem' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                <span>Gross Tourist Payment:</span>
                <strong className="mono">{formatInrFromPaise(invoice.grossPaise)}</strong>
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                <span>SAFAR Platform Commission:</span>
                <span className="mono">{formatInrFromPaise(invoice.safarCommissionPaise)}</span>
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                <span>18% GST on Commission:</span>
                <span className="mono">{formatInrFromPaise(invoice.gstPaise)}</span>
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                <span>0.5% E-Commerce TCS:</span>
                <span className="mono">{formatInrFromPaise(invoice.tcsPaise)}</span>
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between', borderTop: '1px solid var(--border)', paddingTop: '0.4rem' }}>
                <span>Net Operator Escrow Payout:</span>
                <strong className="mono" style={{ color: 'var(--ok)' }}>{formatInrFromPaise(invoice.operatorNetPaise)}</strong>
              </div>
            </div>
          </div>
        </div>
      )}

      <div className="no-print">
        {summary && (
          <>
            <div className="grid-4" style={{ marginBottom: '1.2rem' }}>
              <div className="kpi-card">
                <div className="kpi-label">Verified GMV Captured</div>
                <div className="kpi-value">{formatInrFromPaise(summary.totalGmvPaise)}</div>
                <div style={{ fontSize: '0.78rem', color: 'var(--muted)', marginTop: '0.25rem' }}>
                  {summary.settlementCount} Razorpay-Verified Bookings
                </div>
              </div>
              <div className="kpi-card">
                <div className="kpi-label">SAFAR Safety Fund Commission</div>
                <div className="kpi-value" style={{ color: 'var(--brand)' }}>
                  {formatInrFromPaise(summary.totalSafarCommissionPaise)}
                </div>
                <div className="mono" style={{ fontSize: '0.75rem', color: 'var(--muted)', marginTop: '0.25rem' }}>
                  GST {formatInrFromPaise(summary.totalGstPaise)} · TCS {formatInrFromPaise(summary.totalTcsPaise)}
                </div>
              </div>
              <div className="kpi-card">
                <div className="kpi-label">Operator Payouts Released</div>
                <div className="kpi-value" style={{ color: 'var(--ok)' }}>
                  {formatInrFromPaise(summary.releasedOperatorNetPaise)}
                </div>
                <div className="mono" style={{ fontSize: '0.75rem', color: 'var(--muted)', marginTop: '0.25rem' }}>
                  Held in Escrow: {formatInrFromPaise(summary.escrowHeldNetPaise)}
                </div>
              </div>
              <div className="kpi-card">
                <div className="kpi-label">Frozen on Safety Hold (`P15`)</div>
                <div className="kpi-value" style={{ color: 'var(--danger)' }}>
                  {formatInrFromPaise(summary.onHoldSafetyNetPaise)}
                </div>
                <div style={{ fontSize: '0.78rem', color: 'var(--muted)', marginTop: '0.25rem' }}>
                  Auto-frozen on SOS / Coercion
                </div>
              </div>
            </div>

            <div className="card" style={{ marginBottom: '1.25rem' }}>
              <div className="eyebrow">LIVE GMV WATERFALL ALLOCATION (`BIGINT` PAISE PRECISION)</div>
              <div className="grid-3" style={{ gap: '1rem', marginTop: '0.35rem' }}>
                <div>
                  <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: '0.82rem', marginBottom: '0.35rem' }}>
                    <span>Local Verified Operators</span>
                    <strong className="mono">{operatorSharePct.toFixed(1)}%</strong>
                  </div>
                  <div className="bar-track">
                    <div className="bar-fill" style={{ width: `${operatorSharePct}%`, background: 'var(--ok)' }} />
                  </div>
                </div>
                <div>
                  <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: '0.82rem', marginBottom: '0.35rem' }}>
                    <span>SAFAR Corridor Safety Fund</span>
                    <strong className="mono">{commSharePct.toFixed(1)}%</strong>
                  </div>
                  <div className="bar-track">
                    <div className="bar-fill" style={{ width: `${commSharePct}%`, background: 'var(--brand)' }} />
                  </div>
                </div>
                <div>
                  <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: '0.82rem', marginBottom: '0.35rem' }}>
                    <span>Statutory 18% GST + 0.5% TCS</span>
                    <strong className="mono">{taxSharePct.toFixed(1)}%</strong>
                  </div>
                  <div className="bar-track">
                    <div className="bar-fill" style={{ width: `${taxSharePct}%`, background: 'var(--warn)' }} />
                  </div>
                </div>
              </div>
            </div>
          </>
        )}

        <div className="card" style={{ marginBottom: '1.25rem' }}>
          <h3 style={{ marginTop: 0 }}>Escrow Settlements &amp; Safety Holds ({settlements.length})</h3>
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
                  <th>Escrow Gate / Hold Reason</th>
                  <th>Tax Doc</th>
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
                    <td className="mono" style={{ fontWeight: 700, color: 'var(--ok)' }}>{formatInrFromPaise(s.operatorNetPaise)}</td>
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
            <div className="eyebrow">POSTGRESQL APPEND-ONLY TRIGGER · PROOF P13</div>
            <h3 style={{ marginTop: 0 }}>Double-Entry Ledger (`ledger_entries`)</h3>
            {summary && (
              <div className="mono" style={{ fontSize: '0.81rem', color: 'var(--muted)', marginBottom: '0.65rem' }}>
                SUM(DEBIT): <strong>{formatInrFromPaise(summary.totalDebitPaise)}</strong> · SUM(CREDIT):{' '}
                <strong>{formatInrFromPaise(summary.totalCreditPaise)}</strong>
              </div>
            )}
            <div className="table-wrap" style={{ maxHeight: 350, overflowY: 'auto' }}>
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Account</th>
                    <th>Debit</th>
                    <th>Credit</th>
                    <th>Journal Note</th>
                  </tr>
                </thead>
                <tbody>
                  {ledger.map((row) => (
                    <tr key={row.id}>
                      <td><code>{row.accountCode}</code></td>
                      <td className="mono">{row.debitPaise > 0 ? formatInrFromPaise(row.debitPaise) : '—'}</td>
                      <td className="mono">{row.creditPaise > 0 ? formatInrFromPaise(row.creditPaise) : '—'}</td>
                      <td style={{ fontSize: '0.78rem', color: 'var(--muted)' }}>{row.note}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>

          <div className="card">
            <div className="eyebrow">FISCAL SELF-SUSTAINABILITY SIMULATOR</div>
            <h3 style={{ marginTop: 0 }}>Statewide Self-Funding Safety Revenue Model</h3>
            <p style={{ color: 'var(--muted)', fontSize: '0.85rem', marginTop: 0 }}>
              Models how verified marketplace commissions self-fund 24x7 Meghalaya tourist police booths &amp; corridor patrol units without taxpayer subsidy.
            </p>

            <div style={{ display: 'grid', gap: '0.85rem' }}>
              <div>
                <label className="label">
                  Monthly Verified Tourists: <strong className="mono">{Number(monthlyTourists).toLocaleString('en-IN')}</strong>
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
                  Avg Verified Marketplace Spend / Tourist: <strong className="mono">{formatInrWhole(avgSpendInr)}</strong>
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
                  Blended SAFAR Commission Rate: <strong className="mono">{avgCommissionPct}%</strong>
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

              <div style={{ background: 'var(--surface-alt)', border: '1px solid var(--border)', borderRadius: '0.65rem', padding: '0.95rem', display: 'grid', gap: '0.45rem', fontSize: '0.88rem' }}>
                <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                  <span>Projected Monthly Verified GMV:</span>
                  <strong className="mono">{formatInrWhole(projection.monthlyGmvInr)}</strong>
                </div>
                <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                  <span>Monthly SAFAR Safety Fund Commission:</span>
                  <strong className="mono" style={{ color: 'var(--brand)' }}>{formatInrWhole(projection.monthlySafarCommissionInr)}</strong>
                </div>
                <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                  <span>Annual SAFAR Safety Fund Revenue:</span>
                  <strong className="mono" style={{ color: 'var(--ok)' }}>{formatInrWhole(projection.annualSafarCommissionInr)}</strong>
                </div>
                <div style={{ display: 'flex', justifyContent: 'space-between', color: 'var(--muted)' }}>
                  <span>Monthly Statutory GST (18%) + TCS (0.5%):</span>
                  <span className="mono">{formatInrWhole(projection.monthlyGstInr + projection.monthlyTcsInr)}</span>
                </div>
                <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                  <span>Monthly Local Operator Net Earnings:</span>
                  <strong className="mono">{formatInrWhole(projection.monthlyOperatorNetInr)}</strong>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
