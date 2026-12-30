import React, { useCallback, useEffect, useState } from 'react';
import { MapContainer, TileLayer, useMapEvents } from 'react-leaflet';
import { fetchOperatorBookings } from '../../api/marketplaceApi';
import {
  createOperatorTrip,
  fetchOperatorTrips,
  simulateOperatorTripDrive,
  updateOperatorTripStatus,
} from '../../api/tripApi';
import RouteLayer from '../../components/RouteLayer';
import StatusBadge from '../../components/StatusBadge';

const CORRIDOR_PRESET = [
  { lat: 26.1061, lng: 91.5859 },
  { lat: 25.9060, lng: 91.8780 },
  { lat: 25.7360, lng: 91.8930 },
  { lat: 25.5788, lng: 91.8933 },
];

function MapClickWaypointAdder({ onAddPoint }) {
  useMapEvents({
    click(e) {
      onAddPoint({
        lat: Number(e.latlng.lat.toFixed(5)),
        lng: Number(e.latlng.lng.toFixed(5)),
      });
    },
  });
  return null;
}

export default function CabTripsPage() {
  const [trips, setTrips] = useState([]);
  const [bookings, setBookings] = useState([]);
  const [selectedTrip, setSelectedTrip] = useState(null);
  const [touristCode, setTouristCode] = useState('SAFAR-2026-0001');
  const [bookingId, setBookingId] = useState('');
  const [driverName, setDriverName] = useState('Bantei Kharkongor');
  const [driverPhone, setDriverPhone] = useState('+91-98630-44221');
  const [vehicleNo, setVehicleNo] = useState('ML-05-T-4821');
  const [waypoints, setWaypoints] = useState(CORRIDOR_PRESET);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');

  const loadTrips = useCallback(async () => {
    try {
      const [tripRows, bookingRows] = await Promise.all([
        fetchOperatorTrips(),
        fetchOperatorBookings().catch(() => []),
      ]);
      const list = Array.isArray(tripRows) ? tripRows : [];
      setTrips(list);
      if (list.length > 0) {
        setSelectedTrip((prev) => list.find((t) => t.tripId === prev?.tripId) || list[0]);
      }
      setBookings(Array.isArray(bookingRows) ? bookingRows : []);
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'Failed to load operator trips');
    }
  }, []);

  useEffect(() => {
    loadTrips();
  }, [loadTrips]);

  const handleCreateTrip = async (e) => {
    e.preventDefault();
    setError('');
    setMessage('');
    if (waypoints.length < 2) {
      setError('Assigned route needs at least 2 waypoints.');
      return;
    }
    setBusy(true);
    try {
      const created = await createOperatorTrip({
        touristCode: touristCode.trim(),
        bookingId: bookingId || null,
        driverName: driverName.trim(),
        driverPhone: driverPhone.trim(),
        vehicleNo: vehicleNo.trim(),
        route: waypoints,
      });
      setSelectedTrip(created);
      setMessage(`Started monitored PostGIS corridor trip for ${created.touristCode} (${created.vehicleNo}).`);
      await loadTrips();
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'Could not start trip (check tourist tracking consent)');
    } finally {
      setBusy(false);
    }
  };

  const handleSimulateDrive = async (tripId) => {
    setError('');
    setMessage('');
    setBusy(true);
    try {
      const sim = await simulateOperatorTripDrive(tripId);
      setMessage(
        `Simulated corridor drive: ${sim.pingsAccepted}/${sim.pingsSubmitted} pings ingested (route deviation check executed -> Police Command STOMP).`
      );
      await loadTrips();
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'Drive simulation failed');
    } finally {
      setBusy(false);
    }
  };

  const handleCompleteTrip = async (tripId) => {
    setError('');
    setMessage('');
    setBusy(true);
    try {
      await updateOperatorTripStatus(tripId, 'COMPLETED');
      setMessage('Trip marked COMPLETED — linked Cab booking escrow auto-released (`RELEASED`).');
      await loadTrips();
    } catch (err) {
      setError(err?.response?.data?.message || err?.message || 'Failed to update trip status');
    } finally {
      setBusy(false);
    }
  };

  const previewTrip = selectedTrip || {
    touristCode,
    vehicleNo,
    driverName,
    driverPhone,
    status: 'PREVIEW',
    route: waypoints,
  };

  return (
    <div className="page-shell">
      <h2 style={{ marginTop: 0 }}>Cab Corridor Route Assignment &amp; Live PostGIS Telemetry</h2>
      {message && <div className="badge badge-ok" style={{ padding: '0.6rem 0.9rem', marginBottom: '1rem' }}>{message}</div>}
      {error && <div className="badge badge-danger" style={{ padding: '0.6rem 0.9rem', marginBottom: '1rem' }}>{error}</div>}

      <div className="grid-2">
        <div className="card">
          <h3 style={{ marginTop: 0 }}>Assign Monitored Hill Corridor Trip</h3>
          <form onSubmit={handleCreateTrip} style={{ display: 'grid', gap: '0.8rem' }}>
            <div className="grid-2" style={{ gap: '0.75rem' }}>
              <div>
                <label className="label">Verified Tourist Code</label>
                <input
                  className="input"
                  value={touristCode}
                  onChange={(e) => setTouristCode(e.target.value)}
                  required
                />
              </div>
              <div>
                <label className="label">Link Confirmed Cab Booking (Escrow)</label>
                <select
                  className="select"
                  value={bookingId}
                  onChange={(e) => setBookingId(e.target.value)}
                >
                  <option value="">(Optional — Walk-In Dispatch)</option>
                  {bookings
                    .filter((b) => b.category === 'CAB')
                    .map((b) => (
                      <option key={b.id} value={b.id}>
                        {b.bookingCode} · {b.status}
                      </option>
                    ))}
                </select>
              </div>
            </div>

            <div className="grid-3" style={{ gap: '0.75rem' }}>
              <div>
                <label className="label">Driver Name</label>
                <input className="input" value={driverName} onChange={(e) => setDriverName(e.target.value)} required />
              </div>
              <div>
                <label className="label">Driver Phone</label>
                <input className="input" value={driverPhone} onChange={(e) => setDriverPhone(e.target.value)} required />
              </div>
              <div>
                <label className="label">Vehicle Reg. No.</label>
                <input className="input" value={vehicleNo} onChange={(e) => setVehicleNo(e.target.value)} required />
              </div>
            </div>

            <div style={{ background: 'var(--surface-alt)', padding: '0.75rem', borderRadius: '0.55rem', fontSize: '0.84rem' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.35rem' }}>
                <strong>Route Waypoints ({waypoints.length}) — Click Map to Append</strong>
                <div style={{ display: 'flex', gap: '0.4rem' }}>
                  <button type="button" className="btn btn-outline" style={{ padding: '0.2rem 0.55rem', fontSize: '0.76rem' }} onClick={() => { setSelectedTrip(null); setWaypoints(CORRIDOR_PRESET); }}>
                    Guwahati→Shillong Preset
                  </button>
                  <button type="button" className="btn btn-outline" style={{ padding: '0.2rem 0.55rem', fontSize: '0.76rem' }} onClick={() => { setSelectedTrip(null); setWaypoints([]); }}>
                    Clear
                  </button>
                </div>
              </div>
              <code>
                {waypoints.map((p) => `[${p.lat}, ${p.lng}]`).join(' -> ') || 'Click on map to add at least 2 points'}
              </code>
            </div>

            <button type="submit" className="btn" disabled={busy}>
              {busy ? 'Starting Trip...' : 'Start Monitored Corridor Trip'}
            </button>
          </form>
        </div>

        <div className="card" style={{ padding: 0, overflow: 'hidden', minHeight: 420 }}>
          <MapContainer center={[25.75, 91.82]} zoom={9} style={{ width: '100%', height: '100%', minHeight: 420 }}>
            <TileLayer
              attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'
              url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
            />
            <MapClickWaypointAdder
              onAddPoint={(pt) => {
                setSelectedTrip(null);
                setWaypoints((prev) => [...prev, pt]);
              }}
            />
            <RouteLayer trip={previewTrip} />
          </MapContainer>
        </div>
      </div>

      <div className="card" style={{ marginTop: '1.25rem' }}>
        <h3 style={{ marginTop: 0 }}>Operator Monitored Trips ({trips.length})</h3>
        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th>Tourist</th>
                <th>Vehicle / Driver</th>
                <th>Driver Phone</th>
                <th>Status</th>
                <th>Last Ping</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {trips.map((t) => (
                <tr key={t.tripId}>
                  <td><code>{t.touristCode || '—'}</code></td>
                  <td>{t.vehicleNo} · {t.driverName}</td>
                  <td>{t.driverPhone}</td>
                  <td><StatusBadge status={t.status} /></td>
                  <td>{t.lastPingAt ? new Date(t.lastPingAt).toLocaleTimeString() : 'Awaiting GPS'}</td>
                  <td style={{ display: 'flex', gap: '0.4rem', flexWrap: 'wrap' }}>
                    <button
                      type="button"
                      className="btn btn-outline"
                      style={{ padding: '0.28rem 0.55rem', fontSize: '0.78rem' }}
                      onClick={() => setSelectedTrip(t)}
                    >
                      View Route
                    </button>
                    {t.status === 'ACTIVE' && (
                      <>
                        <button
                          type="button"
                          className="btn btn-outline"
                          style={{ padding: '0.28rem 0.55rem', fontSize: '0.78rem' }}
                          disabled={busy}
                          onClick={() => handleSimulateDrive(t.tripId)}
                        >
                          Simulate Drive (`P10`)
                        </button>
                        <button
                          type="button"
                          className="btn"
                          style={{ padding: '0.28rem 0.55rem', fontSize: '0.78rem' }}
                          disabled={busy}
                          onClick={() => handleCompleteTrip(t.tripId)}
                        >
                          Complete &amp; Release Escrow
                        </button>
                      </>
                    )}
                  </td>
                </tr>
              ))}
              {trips.length === 0 && (
                <tr>
                  <td colSpan={6} style={{ textAlign: 'center', color: 'var(--muted)' }}>No trips created yet.</td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
