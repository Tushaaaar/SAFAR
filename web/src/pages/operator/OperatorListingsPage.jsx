import React, { useCallback, useEffect, useMemo, useState } from 'react';
import {
  createOperatorListing,
  fetchOperatorBookings,
  fetchOperatorListings,
} from '../../api/marketplaceApi';
import { useAuth } from '../../auth/AuthContext';
import StatusBadge from '../../components/StatusBadge';
import { emitToast } from '../../components/ToastHost';
import { formatInrFromPaise } from '../../utils/moneyAndProjection';

const DEFAULT_CAB_ROUTE = '[[26.1061,91.5859],[25.9060,91.8780],[25.7360,91.8930],[25.5788,91.8933]]';

const CATEGORY_LABELS = {
  HOTEL: 'Heritage Homestay / Hotel Suite (10% SAFAR Comm.)',
  TOUR: 'Guided Eco-Trail / Cultural Tour (15% SAFAR Comm.)',
  CAB: 'PostGIS Route-Monitored Safe Cab (12% SAFAR Comm.)',
  BIKE: '6-Digit OTP Adventure Bike Rental (15% SAFAR Comm.)',
};

export default function OperatorListingsPage() {
  const { persona, workspace } = useAuth();
  const allowedCategories = useMemo(() => {
    if (workspace?.allowedListingCategories?.length > 0) {
      return workspace.allowedListingCategories;
    }
    if (persona === 'CAB') return ['CAB'];
    if (persona === 'BIKE') return ['BIKE'];
    return ['HOTEL', 'TOUR'];
  }, [persona, workspace]);

  const [listings, setListings] = useState([]);
  const [bookings, setBookings] = useState([]);
  const [form, setForm] = useState({
    title: '',
    category: allowedCategories[0],
    priceInr: persona === 'BIKE' ? '1200' : persona === 'CAB' ? '2200' : '3800',
    description: '',
    lat: '25.5788',
    lng: '91.8933',
    defaultRouteJson: DEFAULT_CAB_ROUTE,
  });
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    setForm((prev) => ({ ...prev, category: allowedCategories[0] }));
  }, [allowedCategories]);

  const loadData = useCallback(async () => {
    try {
      const [l, b] = await Promise.all([fetchOperatorListings(), fetchOperatorBookings()]);
      setListings(Array.isArray(l) ? l : []);
      setBookings(Array.isArray(b) ? b : []);
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'Failed to load operator catalog');
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleCreate = async (e) => {
    e.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      const pricePaise = Math.round(Number(form.priceInr) * 100);
      await createOperatorListing({
        title: form.title.trim(),
        category: form.category,
        description: form.description.trim(),
        pricePaise,
        lat: form.lat ? Number(form.lat) : null,
        lng: form.lng ? Number(form.lng) : null,
        defaultRouteJson: form.category === 'CAB' ? form.defaultRouteJson.trim() || DEFAULT_CAB_ROUTE : null,
      });
      emitToast(`Published ${form.category} tariff with server-locked paise pricing.`);
      setForm({ ...form, title: '', description: '' });
      await loadData();
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'Listing creation failed');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="page-shell">
      <div className="workspace-hero">
        <div>
          <div className="eyebrow">
            {workspace?.organization?.orgName || persona} · CATEGORY-LOCKED CATALOG
          </div>
          <h2 style={{ margin: 0 }}>
            {persona === 'CAB' && 'Safe Cab Corridor Tariffs & Passenger Bookings'}
            {persona === 'BIKE' && 'Adventure Bike Rental Fleet & OTP Bookings'}
            {persona !== 'CAB' && persona !== 'BIKE' && 'Homestay Suites, Guided Tours & Guest Reservations'}
          </h2>
          <div style={{ color: 'var(--muted)', fontSize: '0.88rem', marginTop: '0.2rem' }}>
            Permitted categories for your organization: <code>{allowedCategories.join(', ')}</code> (enforced server-side).
          </div>
        </div>
        <div className="mono" style={{ fontSize: '0.82rem', color: 'var(--muted)' }}>
          {listings.length} Active Tariffs · {bookings.length} Reservations
        </div>
      </div>

      {error && <div className="badge badge-danger" style={{ padding: '0.6rem 0.9rem', marginBottom: '1rem' }}>{error}</div>}

      <div className="grid-2">
        <div className="card">
          <h3 style={{ marginTop: 0 }}>Publish Verified Tariff</h3>
          <form onSubmit={handleCreate} style={{ display: 'grid', gap: '0.82rem' }}>
            <div>
              <label className="label">Service Title</label>
              <input
                className="input"
                value={form.title}
                onChange={(e) => setForm({ ...form, title: e.target.value })}
                placeholder={
                  persona === 'CAB'
                    ? 'e.g. Shillong → Dawki Crystal River Monitored Cab'
                    : persona === 'BIKE'
                    ? 'e.g. Royal Enfield Scram 411 (Full Day)'
                    : 'e.g. Heritage Pine Suite with Breakfast'
                }
                required
              />
            </div>

            <div className="grid-2" style={{ gap: '0.75rem' }}>
              <div>
                <label className="label">Authorized Category</label>
                <select
                  className="select"
                  value={form.category}
                  onChange={(e) => setForm({ ...form, category: e.target.value })}
                  disabled={allowedCategories.length === 1}
                >
                  {allowedCategories.map((cat) => (
                    <option key={cat} value={cat}>
                      {CATEGORY_LABELS[cat] || cat}
                    </option>
                  ))}
                </select>
              </div>
              <div>
                <label className="label">Server-Locked Tariff (₹ INR)</label>
                <input
                  className="input mono"
                  type="number"
                  min="10"
                  step="1"
                  value={form.priceInr}
                  onChange={(e) => setForm({ ...form, priceInr: e.target.value })}
                  required
                />
              </div>
            </div>

            <div>
              <label className="label">Service &amp; Safety Inclusion Details</label>
              <input
                className="input"
                value={form.description}
                onChange={(e) => setForm({ ...form, description: e.target.value })}
                placeholder="Describe inclusions, pickup point, or safety gear"
              />
            </div>

            <div className="grid-2" style={{ gap: '0.75rem' }}>
              <div>
                <label className="label">Pickup / Location Latitude</label>
                <input className="input mono" value={form.lat} onChange={(e) => setForm({ ...form, lat: e.target.value })} />
              </div>
              <div>
                <label className="label">Pickup / Location Longitude</label>
                <input className="input mono" value={form.lng} onChange={(e) => setForm({ ...form, lng: e.target.value })} />
              </div>
            </div>

            <button type="submit" className="btn" disabled={submitting}>
              {submitting ? 'Publishing...' : 'Publish SAFAR-Verified Tariff'}
            </button>
          </form>
        </div>

        <div className="card">
          <h3 style={{ marginTop: 0 }}>Published Organization Tariffs ({listings.length})</h3>
          <div style={{ display: 'grid', gap: '0.7rem' }}>
            {listings.map((item) => (
              <div
                key={item.id}
                style={{
                  padding: '0.85rem',
                  borderRadius: '0.65rem',
                  border: '1px solid var(--border)',
                  background: 'var(--surface-alt)',
                  display: 'flex',
                  justifyContent: 'space-between',
                  alignItems: 'center',
                  gap: '0.75rem',
                }}
              >
                <div>
                  <div style={{ fontWeight: 700 }}>{item.title}</div>
                  <div style={{ fontSize: '0.8rem', color: 'var(--muted)' }}>
                    {item.category} · {item.city} · {item.description}
                  </div>
                </div>
                <div style={{ textAlign: 'right', whiteSpace: 'nowrap' }}>
                  <div className="mono" style={{ fontWeight: 700, fontSize: '1.02rem' }}>
                    {formatInrFromPaise(item.pricePaise)}
                  </div>
                  <StatusBadge status={item.active ? 'ACTIVE' : 'INACTIVE'} />
                </div>
              </div>
            ))}
            {listings.length === 0 && (
              <p style={{ color: 'var(--muted)' }}>No tariffs published yet.</p>
            )}
          </div>
        </div>
      </div>

      <div className="card" style={{ marginTop: '1.25rem' }}>
        <h3 style={{ marginTop: 0 }}>Incoming Escrow Bookings for {workspace?.organization?.orgName || 'My Organization'} ({bookings.length})</h3>
        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th>Booking Ref</th>
                <th>Service</th>
                <th>Category</th>
                <th>Units</th>
                <th>Gross Captured</th>
                <th>SAFAR Fee</th>
                <th>Net Escrow Payout</th>
                <th>Lifecycle</th>
              </tr>
            </thead>
            <tbody>
              {bookings.map((b) => (
                <tr key={b.id}>
                  <td><code>{b.bookingCode}</code></td>
                  <td style={{ fontWeight: 600 }}>{b.listingTitle}</td>
                  <td className="mono">{b.category}</td>
                  <td className="mono">{b.units}</td>
                  <td className="mono">{formatInrFromPaise(b.grossPaise)}</td>
                  <td className="mono">{formatInrFromPaise(b.commissionPaise)}</td>
                  <td className="mono" style={{ fontWeight: 700, color: 'var(--ok)' }}>
                    {formatInrFromPaise(b.operatorNetPaise)}
                  </td>
                  <td><StatusBadge status={b.status} /></td>
                </tr>
              ))}
              {bookings.length === 0 && (
                <tr>
                  <td colSpan={8} style={{ textAlign: 'center', color: 'var(--muted)' }}>
                    No tourist bookings captured yet.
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
