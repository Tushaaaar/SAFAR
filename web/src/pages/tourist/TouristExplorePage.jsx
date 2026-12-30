import React, { useCallback, useEffect, useState } from 'react';
import { QRCodeSVG } from 'qrcode.react';
import {
  acknowledgeTouristAlertPin,
  createTouristBooking,
  fetchPublicListings,
  fetchTouristActiveOtp,
  fetchTouristAlerts,
  fetchTouristBookings,
  fetchTouristSelfProfile,
  triggerTouristSos,
  updateTouristConsent,
} from '../../api/marketplaceApi';
import PaymentCheckoutModal from '../../components/PaymentCheckoutModal';
import StatusBadge from '../../components/StatusBadge';
import { formatInrFromPaise } from '../../utils/moneyAndProjection';

const CATEGORIES = ['ALL', 'HOTEL', 'CAB', 'BIKE', 'TOUR'];

export default function TouristExplorePage() {
  const [tab, setTab] = useState('MARKET');
  const [category, setCategory] = useState('ALL');
  const [listings, setListings] = useState([]);
  const [unitsByListing, setUnitsByListing] = useState({});
  const [bookings, setBookings] = useState([]);
  const [profile, setProfile] = useState(null);
  const [activeOtp, setActiveOtp] = useState(null);
  const [alerts, setAlerts] = useState([]);
  const [pinByAlert, setPinByAlert] = useState({});
  const [checkoutSession, setCheckoutSession] = useState(null);
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');
  const [busyId, setBusyId] = useState('');

  const loadAll = useCallback(async (selectedCat = category) => {
    try {
      const [listData, bookingData, selfData, otpData, alertData] = await Promise.all([
        fetchPublicListings(selectedCat),
        fetchTouristBookings().catch(() => []),
        fetchTouristSelfProfile().catch(() => null),
        fetchTouristActiveOtp().catch(() => null),
        fetchTouristAlerts().catch(() => []),
      ]);
      setListings(Array.isArray(listData) ? listData : []);
      setBookings(Array.isArray(bookingData) ? bookingData : []);
      setProfile(selfData);
      setActiveOtp(otpData);
      setAlerts(Array.isArray(alertData) ? alertData : []);
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'Failed to load marketplace');
    }
  }, [category]);

  useEffect(() => {
    loadAll(category);
  }, [category, loadAll]);

  const handleBookNow = async (listing) => {
    setError('');
    setMessage('');
    setBusyId(listing.id);
    try {
      const units = Number(unitsByListing[listing.id] || 1);
      const session = await createTouristBooking({ listingId: listing.id, units });
      setCheckoutSession(session);
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'Could not initiate booking');
    } finally {
      setBusyId('');
    }
  };

  const handlePaymentVerified = async (verified) => {
    setCheckoutSession(null);
    setMessage(
      `Booking ${verified.booking.bookingCode} CONFIRMED — ${formatInrFromPaise(verified.booking.grossPaise)} captured into SAFAR Escrow (${verified.payment.settlementStatus}).`
    );
    setTab('BOOKINGS');
    await loadAll(category);
  };

  const handleConsentToggle = async () => {
    if (!profile) return;
    setError('');
    try {
      const updated = await updateTouristConsent(!profile.trackingConsent);
      setProfile(updated);
      setMessage(`GPS Corridor Safety Tracking ${updated.trackingConsent ? 'ENABLED' : 'PAUSED'}.`);
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'Consent update failed');
    }
  };

  const handleTriggerSos = async (type) => {
    setError('');
    setMessage('');
    try {
      await triggerTouristSos({
        type,
        lat: 25.5788,
        lng: 91.8933,
        note: `Tourist web emergency ${type} triggered near Ward's Lake, Shillong`,
      });
      setMessage(`Emergency ${type} dispatched to Police Command (<1s STOMP) & active booking escrow placed ON_HOLD_SAFETY.`);
      await loadAll(category);
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'SOS dispatch failed');
    }
  };

  const handleAckPin = async (incidentId) => {
    const pin = (pinByAlert[incidentId] || '').trim();
    if (!pin) return;
    setError('');
    try {
      const ack = await acknowledgeTouristAlertPin(incidentId, pin);
      setMessage(ack?.message || 'Safety check acknowledged.');
      setPinByAlert({ ...pinByAlert, [incidentId]: '' });
      await loadAll(category);
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'Invalid PIN');
    }
  };

  return (
    <div className="page-shell">
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '0.75rem', marginBottom: '0.85rem' }}>
        <div>
          <h2 style={{ margin: 0 }}>Explore SAFAR-Verified Stays, Safe Cabs, Bikes &amp; Eco-Tours</h2>
          <span style={{ color: 'var(--muted)', fontSize: '0.88rem' }}>
            100% Server-Priced Escrow (`SEC-9`) · Funds Released Only on Verified QR Check-In, 6-Digit Bike OTP, or Completed Safe Trip
          </span>
        </div>
        {profile && (
          <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
            <code>{profile.touristCode}</code>
            <StatusBadge status={profile.status} />
          </div>
        )}
      </div>

      {message && <div className="badge badge-ok" style={{ padding: '0.6rem 0.9rem', marginBottom: '1rem' }}>{message}</div>}
      {error && <div className="badge badge-danger" style={{ padding: '0.6rem 0.9rem', marginBottom: '1rem' }}>{error}</div>}

      <div className="pill-tabs">
        <button type="button" className={tab === 'MARKET' ? 'pill-tab active' : 'pill-tab'} onClick={() => setTab('MARKET')}>
          Verified Marketplace ({listings.length})
        </button>
        <button type="button" className={tab === 'BOOKINGS' ? 'pill-tab active' : 'pill-tab'} onClick={() => setTab('BOOKINGS')}>
          My Escrow Bookings ({bookings.length})
        </button>
        <button type="button" className={tab === 'ID_SAFETY' ? 'pill-tab active' : 'pill-tab'} onClick={() => setTab('ID_SAFETY')}>
          My Digital ID · Bike OTP · Emergency SOS
        </button>
      </div>

      {tab === 'MARKET' && (
        <>
          <div className="pill-tabs">
            {CATEGORIES.map((cat) => (
              <button
                key={cat}
                type="button"
                className={category === cat ? 'pill-tab active' : 'pill-tab'}
                onClick={() => setCategory(cat)}
              >
                {cat}
              </button>
            ))}
          </div>

          <div className="grid-2">
            {listings.map((item) => (
              <div key={item.id} className="card" style={{ display: 'flex', flexDirection: 'column', justifyContent: 'space-between', gap: '0.85rem' }}>
                <div>
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.4rem' }}>
                    <StatusBadge status="VERIFIED" label={`SAFAR VERIFIED · ${item.category}`} />
                    <span style={{ fontSize: '0.82rem', color: 'var(--muted)' }}>{item.city}</span>
                  </div>
                  <h3 style={{ margin: '0.2rem 0' }}>{item.title}</h3>
                  <div style={{ fontSize: '0.84rem', color: 'var(--brand)', fontWeight: 600 }}>{item.orgName}</div>
                  <p style={{ fontSize: '0.88rem', color: 'var(--muted)', marginBottom: 0 }}>{item.description}</p>
                </div>

                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', borderTop: '1px solid var(--border)', paddingTop: '0.8rem', gap: '0.6rem', flexWrap: 'wrap' }}>
                  <div>
                    <div style={{ fontSize: '1.2rem', fontWeight: 800 }}>{formatInrFromPaise(item.pricePaise)}</div>
                    <div style={{ fontSize: '0.75rem', color: 'var(--muted)' }}>Escrow-Protected Unit Tariff</div>
                  </div>
                  <div style={{ display: 'flex', alignItems: 'center', gap: '0.45rem' }}>
                    <input
                      type="number"
                      min={1}
                      max={10}
                      className="input"
                      style={{ width: 68 }}
                      value={unitsByListing[item.id] || 1}
                      onChange={(e) => setUnitsByListing({ ...unitsByListing, [item.id]: e.target.value })}
                    />
                    <button
                      type="button"
                      className="btn"
                      disabled={busyId === item.id}
                      onClick={() => handleBookNow(item)}
                    >
                      {busyId === item.id ? 'Creating Order...' : 'Book & Pay'}
                    </button>
                  </div>
                </div>
              </div>
            ))}
          </div>
        </>
      )}

      {tab === 'BOOKINGS' && (
        <div className="card">
          <h3 style={{ marginTop: 0 }}>My Bookings &amp; Escrow Breakdown</h3>
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th>Booking Code</th>
                  <th>Service</th>
                  <th>Operator</th>
                  <th>Category</th>
                  <th>Units</th>
                  <th>Total Paid</th>
                  <th>Status</th>
                </tr>
              </thead>
              <tbody>
                {bookings.map((b) => (
                  <tr key={b.id}>
                    <td><code>{b.bookingCode}</code></td>
                    <td>{b.listingTitle}</td>
                    <td>{b.orgName}</td>
                    <td>{b.category}</td>
                    <td>{b.units}</td>
                    <td style={{ fontWeight: 700 }}>{formatInrFromPaise(b.grossPaise)}</td>
                    <td><StatusBadge status={b.status} /></td>
                  </tr>
                ))}
                {bookings.length === 0 && (
                  <tr>
                    <td colSpan={7} style={{ textAlign: 'center', color: 'var(--muted)' }}>
                      No bookings yet. Select a SAFAR-Verified listing to book via Razorpay Escrow.
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {tab === 'ID_SAFETY' && (
        <div className="grid-2">
          <div className="card" style={{ display: 'grid', gap: '0.85rem' }}>
            <h3 style={{ margin: 0 }}>My Zero-PII Digital Tourist Pass</h3>
            {!profile ? (
              <p style={{ color: 'var(--muted)' }}>Profile unavailable.</p>
            ) : (
              <>
                <div style={{ display: 'flex', gap: '1rem', alignItems: 'center', flexWrap: 'wrap', background: 'var(--surface-alt)', padding: '0.95rem', borderRadius: '0.6rem' }}>
                  {profile.qrToken && (
                    <div style={{ background: '#fff', padding: '0.55rem', borderRadius: '0.5rem', border: '1px solid var(--border)' }}>
                      <QRCodeSVG value={profile.qrToken} size={132} />
                    </div>
                  )}
                  <div style={{ display: 'grid', gap: '0.35rem', fontSize: '0.88rem' }}>
                    <div><strong>{profile.fullName}</strong> (<code>{profile.touristCode}</code>)</div>
                    <div>Nationality: {profile.nationality} · Doc: {profile.docType}</div>
                    <div>Blockchain Anchor: <StatusBadge status={profile.chainSyncStatus} /></div>
                    <div>
                      Tracking Consent: <strong>{profile.trackingConsent ? 'Active' : 'Paused'}</strong>{' '}
                      <button type="button" className="btn btn-outline" style={{ padding: '0.2rem 0.55rem', fontSize: '0.76rem', marginLeft: '0.4rem' }} onClick={handleConsentToggle}>
                        Toggle
                      </button>
                    </div>
                  </div>
                </div>

                <div style={{ border: '1px solid var(--border)', borderRadius: '0.6rem', padding: '0.9rem' }}>
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                    <strong>Active 6-Digit Bike Rental OTP (`P4`)</strong>
                    <button type="button" className="btn btn-outline" style={{ padding: '0.25rem 0.6rem', fontSize: '0.78rem' }} onClick={() => loadAll(category)}>
                      Refresh OTP
                    </button>
                  </div>
                  {activeOtp ? (
                    <div style={{ marginTop: '0.5rem', fontSize: '1.35rem', fontWeight: 800, letterSpacing: '0.15em', color: 'var(--brand)' }}>
                      {activeOtp.otpCode}
                      <span style={{ display: 'block', fontSize: '0.76rem', fontWeight: 400, letterSpacing: 'normal', color: 'var(--muted)' }}>
                        Share only after inspecting your rental bike (expires {new Date(activeOtp.expiresAt).toLocaleTimeString()}).
                      </span>
                    </div>
                  ) : (
                    <div style={{ marginTop: '0.4rem', fontSize: '0.85rem', color: 'var(--muted)' }}>
                      No pending OTP request. When a bike rental operator clicks &ldquo;Send 6-Digit Bike Rental OTP&rdquo;, your code appears here.
                    </div>
                  )}
                </div>
              </>
            )}
          </div>

          <div className="card" style={{ display: 'grid', gap: '0.85rem' }}>
            <h3 style={{ margin: 0 }}>1-Tap Emergency SOS &amp; Dual-PIN Safety Check (`P12` / `P15`)</h3>
            <p style={{ margin: 0, fontSize: '0.86rem', color: 'var(--muted)' }}>
              Triggering SOS alerts Meghalaya Police in &lt;1s and automatically freezes active operator escrow payouts (`ON_HOLD_SAFETY`).
            </p>
            <div style={{ display: 'flex', gap: '0.65rem', flexWrap: 'wrap' }}>
              <button type="button" className="btn btn-danger" onClick={() => handleTriggerSos('SOS_POLICE')}>
                SOS Police Emergency
              </button>
              <button type="button" className="btn btn-outline" onClick={() => handleTriggerSos('SOS_AMBULANCE')}>
                SOS Medical / Ambulance
              </button>
            </div>

            <div style={{ borderTop: '1px solid var(--border)', paddingTop: '0.8rem' }}>
              <strong>Active Safety Prompts ({alerts.length})</strong>
              {alerts.length === 0 ? (
                <p style={{ fontSize: '0.85rem', color: 'var(--muted)' }}>No pending safety prompts on your screen.</p>
              ) : (
                <div style={{ display: 'grid', gap: '0.6rem', marginTop: '0.5rem' }}>
                  {alerts.map((al) => (
                    <div key={al.incidentId} style={{ background: 'var(--warn-bg)', border: '1px solid #fde68a', padding: '0.75rem', borderRadius: '0.55rem' }}>
                      <div style={{ fontWeight: 700, fontSize: '0.88rem' }}>{al.type} — Are you safe?</div>
                      <div style={{ fontSize: '0.8rem', color: 'var(--muted)', marginBottom: '0.45rem' }}>{al.summaryNote}</div>
                      <div style={{ display: 'flex', gap: '0.45rem' }}>
                        <input
                          type="password"
                          className="input"
                          placeholder="Enter Safe or Distress PIN"
                          value={pinByAlert[al.incidentId] || ''}
                          onChange={(e) => setPinByAlert({ ...pinByAlert, [al.incidentId]: e.target.value })}
                        />
                        <button type="button" className="btn" onClick={() => handleAckPin(al.incidentId)}>
                          Confirm PIN
                        </button>
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>
        </div>
      )}

      <PaymentCheckoutModal
        checkoutSession={checkoutSession}
        onClose={() => setCheckoutSession(null)}
        onVerified={handlePaymentVerified}
      />
    </div>
  );
}
