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
  updateTouristPins,
} from '../../api/marketplaceApi';
import PaymentCheckoutModal from '../../components/PaymentCheckoutModal';
import StatusBadge from '../../components/StatusBadge';
import { emitToast } from '../../components/ToastHost';
import { formatInrFromPaise } from '../../utils/moneyAndProjection';

const CATEGORIES = [
  { id: 'ALL', label: 'All Verified Experiences' },
  { id: 'HOTEL', label: 'Heritage Homestays' },
  { id: 'CAB', label: 'Route-Monitored Safe Cabs' },
  { id: 'BIKE', label: 'OTP-Protected Bikes' },
  { id: 'TOUR', label: 'Guided Eco-Trails' },
];

const ESCROW_RULE_BY_CAT = {
  HOTEL: 'Escrow released only after reception scans your signed QR pass',
  TOUR: 'Escrow released only after guide scans your signed QR pass',
  CAB: 'Escrow held during journey & released only on safe corridor arrival',
  BIKE: 'Escrow locked until you inspect the bike & share your 6-digit OTP',
};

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
  const [pinForm, setPinForm] = useState({ currentSafePin: '', newSafePin: '', newDistressPin: '' });
  const [checkoutSession, setCheckoutSession] = useState(null);
  const [sosModalOpen, setSosModalOpen] = useState(false);
  const [error, setError] = useState('');
  const [busyId, setBusyId] = useState('');

  const loadAll = useCallback(
    async (selectedCat = category) => {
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
        setError(err?.response?.data?.message || err?.message || 'Failed to load travel portal');
      }
    },
    [category]
  );

  useEffect(() => {
    loadAll(category);
  }, [category, loadAll]);

  const handleBookNow = async (listing) => {
    setError('');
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
    emitToast(
      `Booking ${verified.booking.bookingCode} confirmed — ${formatInrFromPaise(verified.booking.grossPaise)} protected in SAFAR Escrow.`
    );
    setTab('BOOKINGS');
    await loadAll(category);
  };

  const handleConsentToggle = async () => {
    if (!profile) return;
    try {
      const updated = await updateTouristConsent(!profile.trackingConsent);
      setProfile(updated);
      emitToast(`Corridor GPS Safety Watch ${updated.trackingConsent ? 'enabled' : 'paused'}.`);
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'Consent update failed');
    }
  };

  const handleTriggerSos = async (type) => {
    setError('');
    try {
      await triggerTouristSos({
        type,
        lat: 25.5788,
        lng: 91.8933,
        note: `Tourist emergency ${type} triggered from Meghalaya Travel Portal`,
      });
      setSosModalOpen(false);
      emitToast(`${type} dispatched (<1s STOMP) — active operator escrow placed ON_HOLD_SAFETY.`, 'danger');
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
      emitToast(ack?.message || 'Alert cleared.');
      setPinByAlert({ ...pinByAlert, [incidentId]: '' });
      await loadAll(category);
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'Invalid PIN');
    }
  };

  const handleRotatePins = async (e) => {
    e.preventDefault();
    setError('');
    try {
      await updateTouristPins(pinForm);
      setPinForm({ currentSafePin: '', newSafePin: '', newDistressPin: '' });
      emitToast('Safe & Coercion Dual-PINs rotated securely.');
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'PIN rotation failed');
    }
  };

  return (
    <div className="page-shell">
      {/* Signature Highland Sovereign Digital Pass Hero */}
      {profile && (
        <div className="sovereign-pass" style={{ marginBottom: '1.35rem' }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '1.2rem' }}>
            <div style={{ display: 'flex', gap: '1.15rem', alignItems: 'center', flexWrap: 'wrap' }}>
              {profile.qrToken && (
                <div style={{ background: '#ffffff', padding: '0.6rem', borderRadius: '0.65rem' }}>
                  <QRCodeSVG value={profile.qrToken} size={118} />
                </div>
              )}
              <div>
                <div className="sovereign-pass-strip">
                  SOVEREIGN DIGITAL TOURIST PASS · ZERO-PII PROTECTED
                </div>
                <h2 style={{ margin: '0 0 0.25rem', fontSize: '1.5rem' }}>{profile.fullName}</h2>
                <div className="mono" style={{ fontSize: '0.88rem', opacity: 0.9 }}>
                  {profile.touristCode} · {profile.nationality} · {profile.docType} Vaulted
                </div>
                <div style={{ display: 'flex', gap: '0.45rem', alignItems: 'center', flexWrap: 'wrap', marginTop: '0.55rem' }}>
                  <StatusBadge status={profile.status} />
                  <StatusBadge status={profile.chainSyncStatus} label={`CHAIN ${profile.chainSyncStatus}`} />
                  <button
                    type="button"
                    className="btn btn-outline"
                    style={{ color: '#fff', borderColor: 'rgba(255,255,255,0.35)', padding: '0.25rem 0.65rem', fontSize: '0.76rem' }}
                    onClick={handleConsentToggle}
                  >
                    GPS Watch: {profile.trackingConsent ? 'ON' : 'PAUSED'}
                  </button>
                  {profile.qrToken && (
                    <button
                      type="button"
                      className="btn btn-outline"
                      style={{ color: '#fff', borderColor: 'rgba(255,255,255,0.35)', padding: '0.25rem 0.65rem', fontSize: '0.76rem' }}
                      onClick={() => {
                        navigator.clipboard?.writeText(profile.qrToken);
                        emitToast('Copied your signed QR token.');
                      }}
                    >
                      Copy Signed QR
                    </button>
                  )}
                </div>
              </div>
            </div>

            {/* Live Bike Rental 6-Digit OTP Callout on Pass */}
            <div
              style={{
                background: 'rgba(255, 255, 255, 0.12)',
                border: '1px solid rgba(255, 255, 255, 0.24)',
                borderRadius: '0.8rem',
                padding: '0.9rem 1.1rem',
                minWidth: 250,
              }}
            >
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '0.5rem' }}>
                <span className="mono" style={{ fontSize: '0.72rem', letterSpacing: '0.06em' }}>
                  6-DIGIT BIKE HANDOVER OTP
                </span>
                <button
                  type="button"
                  className="btn btn-outline"
                  style={{ color: '#fff', borderColor: 'rgba(255,255,255,0.3)', padding: '0.18rem 0.5rem', fontSize: '0.72rem' }}
                  onClick={() => loadAll(category)}
                >
                  Check OTP
                </button>
              </div>
              {activeOtp ? (
                <div className="mono" style={{ fontSize: '1.65rem', fontWeight: 700, letterSpacing: '0.16em', color: '#fde68a', marginTop: '0.3rem' }}>
                  {activeOtp.otpCode}
                </div>
              ) : (
                <div style={{ fontSize: '0.8rem', opacity: 0.8, marginTop: '0.35rem' }}>
                  No active handover request. Appears here when a bike operator requests verification.
                </div>
              )}
            </div>
          </div>
        </div>
      )}

      {alerts.length > 0 && (
        <div className="card" style={{ border: '2px solid var(--warn)', background: 'var(--warn-bg)', marginBottom: '1.2rem' }}>
          <div style={{ fontWeight: 800, marginBottom: '0.45rem' }}>
            Corridor Safety Check Prompt ({alerts.length}) — Confirm You Are Safe
          </div>
          <div style={{ display: 'grid', gap: '0.6rem' }}>
            {alerts.map((al) => (
              <div key={al.incidentId} style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '0.6rem' }}>
                <div>
                  <strong>{al.type}</strong>: {al.summaryNote}
                </div>
                <div style={{ display: 'flex', gap: '0.45rem' }}>
                  <input
                    type="password"
                    className="input mono"
                    style={{ width: 170 }}
                    placeholder="Enter 4-6 digit PIN"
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
        </div>
      )}

      {error && <div className="badge badge-danger" style={{ padding: '0.6rem 0.9rem', marginBottom: '1rem' }}>{error}</div>}

      <div className="pill-tabs">
        <button type="button" className={tab === 'MARKET' ? 'pill-tab active' : 'pill-tab'} onClick={() => setTab('MARKET')}>
          Discover Verified Experiences ({listings.length})
        </button>
        <button type="button" className={tab === 'BOOKINGS' ? 'pill-tab active' : 'pill-tab'} onClick={() => setTab('BOOKINGS')}>
          My Escrow Trips ({bookings.length})
        </button>
        <button type="button" className={tab === 'SAFETY' ? 'pill-tab active' : 'pill-tab'} onClick={() => setTab('SAFETY')}>
          Dual-PIN Shield &amp; Emergency SOS
        </button>
      </div>

      {tab === 'MARKET' && (
        <>
          <div className="pill-tabs">
            {CATEGORIES.map((cat) => (
              <button
                key={cat.id}
                type="button"
                className={category === cat.id ? 'pill-tab active' : 'pill-tab'}
                onClick={() => setCategory(cat.id)}
              >
                {cat.label}
              </button>
            ))}
          </div>

          <div className="grid-2">
            {listings.map((item) => (
              <div key={item.id} className="card" style={{ display: 'flex', flexDirection: 'column', justifyContent: 'space-between', gap: '0.95rem' }}>
                <div>
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.5rem' }}>
                    <StatusBadge status="VERIFIED" label={`SAFAR VERIFIED · ${item.category}`} />
                    <span className="mono" style={{ fontSize: '0.78rem', color: 'var(--muted)' }}>{item.city}</span>
                  </div>
                  <h3 style={{ margin: '0.15rem 0 0.25rem', fontSize: '1.16rem' }}>{item.title}</h3>
                  <div style={{ fontSize: '0.85rem', color: 'var(--brand)', fontWeight: 700 }}>{item.orgName}</div>
                  <p style={{ fontSize: '0.88rem', color: 'var(--muted)', margin: '0.5rem 0 0' }}>{item.description}</p>
                  <div style={{ marginTop: '0.65rem', padding: '0.45rem 0.65rem', borderRadius: '0.5rem', background: 'var(--surface-alt)', fontSize: '0.78rem', color: 'var(--muted)' }}>
                    🛡 {ESCROW_RULE_BY_CAT[item.category] || 'Protected in SAFAR Escrow until verified delivery'}
                  </div>
                </div>

                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', borderTop: '1px solid var(--border)', paddingTop: '0.85rem', gap: '0.6rem', flexWrap: 'wrap' }}>
                  <div>
                    <div className="mono" style={{ fontSize: '1.28rem', fontWeight: 700 }}>
                      {formatInrFromPaise(item.pricePaise)}
                    </div>
                    <div style={{ fontSize: '0.74rem', color: 'var(--muted)' }}>Server-Locked Unit Tariff</div>
                  </div>
                  <div style={{ display: 'flex', alignItems: 'center', gap: '0.45rem' }}>
                    <input
                      type="number"
                      min={1}
                      max={10}
                      className="input mono"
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
                      {busyId === item.id ? 'Locking Escrow...' : 'Reserve in Escrow'}
                    </button>
                  </div>
                </div>
              </div>
            ))}
          </div>
        </>
      )}

      {tab === 'BOOKINGS' && (
        <div style={{ display: 'grid', gap: '0.95rem' }}>
          {bookings.map((b) => {
            const released = b.status === 'CHECKED_IN' || b.status === 'COMPLETED';
            return (
              <div key={b.id} className="card">
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '0.6rem', marginBottom: '0.75rem' }}>
                  <div>
                    <span className="mono" style={{ fontSize: '0.82rem', color: 'var(--muted)' }}>{b.bookingCode}</span>
                    <h3 style={{ margin: '0.15rem 0 0' }}>{b.listingTitle}</h3>
                    <div style={{ fontSize: '0.83rem', color: 'var(--muted)' }}>
                      {b.orgName} · {b.category} · {b.units} unit{b.units > 1 ? 's' : ''}
                    </div>
                  </div>
                  <div style={{ textAlign: 'right' }}>
                    <div className="mono" style={{ fontSize: '1.22rem', fontWeight: 700 }}>{formatInrFromPaise(b.grossPaise)}</div>
                    <StatusBadge status={b.status} />
                  </div>
                </div>

                <div className="stepper-grid">
                  <div className="step-card active">
                    <div className="mono" style={{ fontSize: '0.72rem', color: 'var(--brand)', fontWeight: 700 }}>STAGE 1 · CAPTURED</div>
                    <div style={{ fontSize: '0.84rem', fontWeight: 600 }}>Paid into State Escrow Vault</div>
                  </div>
                  <div className={b.status === 'IN_TRANSIT' || released ? 'step-card active' : 'step-card'}>
                    <div className="mono" style={{ fontSize: '0.72rem', color: 'var(--brand)', fontWeight: 700 }}>STAGE 2 · VERIFICATION</div>
                    <div style={{ fontSize: '0.84rem' }}>{ESCROW_RULE_BY_CAT[b.category]}</div>
                  </div>
                  <div className={released ? 'step-card active' : 'step-card'}>
                    <div className="mono" style={{ fontSize: '0.72rem', color: 'var(--ok)', fontWeight: 700 }}>STAGE 3 · OPERATOR PAYOUT</div>
                    <div style={{ fontSize: '0.84rem' }}>
                      {released ? `Released ${formatInrFromPaise(b.operatorNetPaise)} net` : 'Held safely until verified'}
                    </div>
                  </div>
                </div>
              </div>
            );
          })}
          {bookings.length === 0 && (
            <div className="card" style={{ textAlign: 'center', color: 'var(--muted)' }}>
              No trips reserved yet. Choose any SAFAR-Verified experience in the marketplace tab.
            </div>
          )}
        </div>
      )}

      {tab === 'SAFETY' && (
        <div className="grid-2">
          <div className="card">
            <div className="eyebrow">SEC-4 Coercion Camouflage</div>
            <h3 style={{ marginTop: 0 }}>Rotate Safe &amp; Silent-Distress Dual-PINs</h3>
            <p style={{ fontSize: '0.86rem', color: 'var(--muted)' }}>
              Entering your Distress PIN during a coerced roadside check displays the exact same calm green confirmation as your Safe PIN while silently dispatching Meghalaya Police.
            </p>
            <form onSubmit={handleRotatePins} style={{ display: 'grid', gap: '0.75rem' }}>
              <div>
                <label className="label">Current Safe PIN</label>
                <input
                  type="password"
                  className="input mono"
                  value={pinForm.currentSafePin}
                  onChange={(e) => setPinForm({ ...pinForm, currentSafePin: e.target.value })}
                  placeholder="Default seed: 1234"
                  required
                />
              </div>
              <div className="grid-2" style={{ gap: '0.7rem' }}>
                <div>
                  <label className="label">New Safe PIN</label>
                  <input
                    type="password"
                    className="input mono"
                    pattern="\d{4,6}"
                    value={pinForm.newSafePin}
                    onChange={(e) => setPinForm({ ...pinForm, newSafePin: e.target.value })}
                    required
                  />
                </div>
                <div>
                  <label className="label">New Silent-Distress PIN</label>
                  <input
                    type="password"
                    className="input mono"
                    pattern="\d{4,6}"
                    value={pinForm.newDistressPin}
                    onChange={(e) => setPinForm({ ...pinForm, newDistressPin: e.target.value })}
                    required
                  />
                </div>
              </div>
              <button type="submit" className="btn">Save Dual-PINs</button>
            </form>
          </div>

          <div className="card">
            <div className="eyebrow">Immediate Tactical Dispatch</div>
            <h3 style={{ marginTop: 0 }}>Emergency Police &amp; Medical SOS</h3>
            <p style={{ fontSize: '0.86rem', color: 'var(--muted)' }}>
              Dispatches live coordinates to Shillong Police Command in &lt;1 second over STOMP and automatically freezes active booking payouts (`ON_HOLD_SAFETY`).
            </p>
            <div style={{ display: 'grid', gap: '0.7rem', marginTop: '1rem' }}>
              <button type="button" className="btn btn-danger" onClick={() => handleTriggerSos('SOS_POLICE')}>
                Trigger SOS Police Dispatch Now
              </button>
              <button type="button" className="btn btn-outline" onClick={() => handleTriggerSos('SOS_AMBULANCE')}>
                Trigger SOS Medical / Ambulance Dispatch
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Floating 1-Thumb Emergency SOS Trigger */}
      <button type="button" className="floating-sos-pill" onClick={() => setSosModalOpen(true)}>
        🚨 1-TAP EMERGENCY SOS
      </button>

      {sosModalOpen && (
        <div className="modal-backdrop">
          <div className="modal-card">
            <h3 style={{ marginTop: 0 }}>Confirm Emergency SOS Dispatch</h3>
            <p style={{ color: 'var(--muted)', fontSize: '0.9rem' }}>
              Alerts Meghalaya Police Command (&lt;1s STOMP) and freezes active operator escrow payouts (`ON_HOLD_SAFETY`).
            </p>
            <div style={{ display: 'grid', gap: '0.7rem', marginTop: '1rem' }}>
              <button type="button" className="btn btn-danger" onClick={() => handleTriggerSos('SOS_POLICE')}>
                DISPATCH POLICE EMERGENCY (SOS_POLICE)
              </button>
              <button type="button" className="btn btn-outline" onClick={() => handleTriggerSos('SOS_AMBULANCE')}>
                DISPATCH MEDICAL / AMBULANCE (SOS_AMBULANCE)
              </button>
              <button type="button" className="btn btn-outline" onClick={() => setSosModalOpen(false)}>
                Cancel
              </button>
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
