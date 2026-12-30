import React, { useCallback, useEffect, useState } from 'react';
import {
  createOperatorListing,
  fetchOperatorBookings,
  fetchOperatorListings,
} from '../../api/marketplaceApi';
import StatusBadge from '../../components/StatusBadge';
import { formatInrFromPaise } from '../../utils/moneyAndProjection';

const DEFAULT_CAB_ROUTE = '[[26.1061,91.5859],[25.9060,91.8780],[25.7360,91.8930],[25.5788,91.8933]]';

export default function OperatorListingsPage() {
  const [listings, setListings] = useState([]);
  const [bookings, setBookings] = useState([]);
  const [form, setForm] = useState({
    title: '',
    category: 'HOTEL',
    priceInr: '2500',
    description: '',
    lat: '25.5788',
    lng: '91.8933',
    defaultRouteJson: '',
  });
  const [submitting, setSubmitting] = useState(false);
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');

  const loadData = useCallback(async () => {
    try {
      const [l, b] = await Promise.all([fetchOperatorListings(), fetchOperatorBookings()]);
      setListings(Array.isArray(l) ? l : []);
      setBookings(Array.isArray(b) ? b : []);
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'Failed to load operator marketplace data');
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleCreate = async (e) => {
    e.preventDefault();
    setError('');
    setMessage('');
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
        defaultRouteJson:
          form.category === 'CAB'
            ? form.defaultRouteJson.trim() || DEFAULT_CAB_ROUTE
            : null,
      });
      setMessage('Published new SAFAR-Verified listing with server-locked paise pricing.');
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
      <h2 style={{ marginTop: 0 }}>Operator Verified Listings &amp; Incoming Escrow Bookings</h2>
      {message && <div className="badge badge-ok" style={{ padding: '0.55rem 0.8rem', marginBottom: '1rem' }}>{message}</div>}
      {error && <div className="badge badge-danger" style={{ padding: '0.55rem 0.8rem', marginBottom: '1rem' }}>{error}</div>}

      <div className="grid-2">
        <div className="card">
          <h3 style={{ marginTop: 0 }}>Publish SAFAR-Verified Service</h3>
          <form onSubmit={handleCreate} style={{ display: 'grid', gap: '0.8rem' }}>
            <div>
              <label className="label">Service Title</label>
              <input
                className="input"
                value={form.title}
                onChange={(e) => setForm({ ...form, title: e.target.value })}
                placeholder="e.g. Laitlum Canyon Safe Day Cab"
                required
              />
            </div>

            <div className="grid-2" style={{ gap: '0.75rem' }}>
              <div>
                <label className="label">Category (Sets Commission Rule)</label>
                <select
                  className="select"
                  value={form.category}
                  onChange={(e) => setForm({ ...form, category: e.target.value })}
                >
                  <option value="HOTEL">Hotel / Homestay (10% Comm.)</option>
                  <option value="CAB">Safe Cab Corridor (12% Comm.)</option>
                  <option value="BIKE">Bike Rental + OTP (15% Comm.)</option>
                  <option value="TOUR">Guided Eco-Tour (15% Comm.)</option>
                </select>
              </div>
              <div>
                <label className="label">Unit Price (₹ INR)</label>
                <input
                  className="input"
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
              <label className="label">Description</label>
              <input
                className="input"
                value={form.description}
                onChange={(e) => setForm({ ...form, description: e.target.value })}
                placeholder="Highlights, safety escort, or check-in instructions"
              />
            </div>

            <div className="grid-2" style={{ gap: '0.75rem' }}>
              <div>
                <label className="label">Latitude</label>
                <input className="input" value={form.lat} onChange={(e) => setForm({ ...form, lat: e.target.value })} />
              </div>
              <div>
                <label className="label">Longitude</label>
                <input className="input" value={form.lng} onChange={(e) => setForm({ ...form, lng: e.target.value })} />
              </div>
            </div>

            <button type="submit" className="btn" disabled={submitting}>
              {submitting ? 'Publishing...' : 'Publish Verified Listing'}
            </button>
          </form>
        </div>

        <div className="card">
          <h3 style={{ marginTop: 0 }}>My Active Listings ({listings.length})</h3>
          <div style={{ display: 'grid', gap: '0.7rem' }}>
            {listings.map((item) => (
              <div
                key={item.id}
                style={{
                  padding: '0.8rem',
                  borderRadius: '0.6rem',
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
                  <div style={{ fontWeight: 800 }}>{formatInrFromPaise(item.pricePaise)}</div>
                  <StatusBadge status={item.active ? 'ACTIVE' : 'INACTIVE'} />
                </div>
              </div>
            ))}
            {listings.length === 0 && (
              <p style={{ color: 'var(--muted)' }}>No listings registered for this operator organization yet.</p>
            )}
          </div>
        </div>
      </div>

      <div className="card" style={{ marginTop: '1.25rem' }}>
        <h3 style={{ marginTop: 0 }}>Incoming Bookings for My Organization ({bookings.length})</h3>
        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th>Booking Code</th>
                <th>Listing</th>
                <th>Category</th>
                <th>Units</th>
                <th>Gross Paid</th>
                <th>SAFAR Comm.</th>
                <th>Operator Net</th>
                <th>Status</th>
              </tr>
            </thead>
            <tbody>
              {bookings.map((b) => (
                <tr key={b.id}>
                  <td><code>{b.bookingCode}</code></td>
                  <td>{b.listingTitle}</td>
                  <td>{b.category}</td>
                  <td>{b.units}</td>
                  <td>{formatInrFromPaise(b.grossPaise)}</td>
                  <td>{formatInrFromPaise(b.commissionPaise)}</td>
                  <td style={{ fontWeight: 700, color: 'var(--ok)' }}>{formatInrFromPaise(b.operatorNetPaise)}</td>
                  <td><StatusBadge status={b.status} /></td>
                </tr>
              ))}
              {bookings.length === 0 && (
                <tr>
                  <td colSpan={8} style={{ textAlign: 'center', color: 'var(--muted)' }}>No tourist bookings received yet.</td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
