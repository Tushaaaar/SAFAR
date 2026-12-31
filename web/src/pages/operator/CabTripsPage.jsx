import React, { useCallback, useEffect, useState } from 'react';
import { MapContainer, TileLayer, useMapEvents } from 'react-leaflet';
import { useSearchParams } from 'react-router-dom';
import { fetchOperatorBookings } from '../../api/marketplaceApi';
import {
  createOperatorTrip,
  fetchOperatorTrips,
  simulateOperatorTripDrive,
  updateOperatorTripStatus,
} from '../../api/tripApi';
import { useAuth } from '../../auth/AuthContext';
import RouteLayer from '../../components/RouteLayer';
import StatusBadge from '../../components/StatusBadge';
import { emitToast } from '../../components/ToastHost';
import { DEMO_MODE } from '../../utils/appMode';
import { TILE_ATTRIBUTION, TILE_URL } from '../../utils/mapTiles';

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
  const { workspace } = useAuth();
  const [searchParams] = useSearchParams();
  const queryTouristCode = searchParams.get('touristCode');

  const [trips, setTrips] = useState([]);
  const [bookings, setBookings] = useState([]);
  const [selectedTrip, setSelectedTrip] = useState(null);
  const [touristCode, setTouristCode] = useState(
    queryTouristCode || (DEMO_MODE ? 'SAFAR-2026-0001' : '')
  );
  const [bookingId, setBookingId] = useState('');
  const [driverName, setDriverName] = useState('Bantei Kharkongor');
  const [driverPhone, setDriverPhone] = useState('+91-98630-44221');
  const [vehicleNo, setVehicleNo] = useState('ML-05-T-4821');
  const [waypoints, setWaypoints] = useState(CORRIDOR_PRESET);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');

  useEffect(() => {
    if (queryTouristCode) {
      setTouristCode(queryTouristCode);
    }
  }, [queryTouristCode]);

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
      const cabBookings = (Array.isArray(bookingRows) ? bookingRows : []).filter(
        (b) => b.category === 'CAB'
      );
      setBookings(cabBookings);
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
      const msg = `Started monitored PostGIS corridor trip for ${created.touristCode} (${created.vehicleNo}).`;
      setMessage(msg);
      emitToast(msg);
      await loadTrips();
    } catch (err) {
      const errMsg =
        err?.response?.data?.message || err?.message || 'Could not start trip (check tourist tracking consent)';
      setError(errMsg);
      emitToast(errMsg, 'danger');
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
      const msg = `Simulated corridor drive: ${sim.pingsAccepted}/${sim.pingsSubmitted} pings ingested (route deviation check -> Police STOMP).`;
      setMessage(msg);
      emitToast(msg);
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
      const msg = 'Corridor trip COMPLETED — linked Cab booking escrow auto-released (`RELEASED`).';
      setMessage(msg);
      emitToast(msg);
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

  const activeCount = trips.filter((t) => t.status === 'ACTIVE').length;
  const completedCount = trips.filter((t) => t.status === 'COMPLETED').length;

  return (
    <div className="page-shell">
      <div className="workspace-hero">
        <div>
          <div className="eyebrow">HIGHWAY COBALT CORRIDOR DISPATCH · POSTGIS SRID 4326</div>
          <h2 style={{ margin: 0 }}>Cab Corridor Route Assignment &amp; Live GPS Telemetry</h2>
          <div style={{ color: 'var(--muted)', fontSize: '0.88rem', marginTop: '0.2rem', maxWidth: 820 }}>
            Assign verified passengers to a monitored Guwahati–Shillong–Cherrapunji LineString route. Off-corridor deviations (`&gt;500m`) alert Police Command automatically, and trip completion unlocks cab escrow.
          </div>
        </div>
        {workspace?.organization && (
          <div style={{ textAlign: 'right' }}>
            <StatusBadge status="ACTIVE" label="CORRIDOR FLEET DESK" />
            <div className="mono" style={{ fontSize: '0.78rem', color: 'var(--muted)', marginTop: '0.25rem' }}>
              {workspace.organization.orgName} · {workspace.organization.city}
            </div>
          </div>
        )}
      </div>

      <div className="kpi-strip">
        <div className="kpi-card">
          <div className="kpi-label">Active Corridor Vehicles</div>
          <div className="kpi-value" style={{ color: 'var(--brand)' }}>{activeCount}</div>
        </div>
        <div className="kpi-card">
          <div className="kpi-label">Completed Safe Arrivals</div>
          <div className="kpi-value" style={{ color: 'var(--ok)' }}>{completedCount}</div>
        </div>
        <div className="kpi-card">
          <div className="kpi-label">Cab Escrows Ready to Link</div>
          <div className="kpi-value">{bookings.length}</div>
        </div>
        <div className="kpi-card">
          <div className="kpi-label">Draft Waypoints Plotted</div>
          <div className="kpi-value">{waypoints.length}</div>
        </div>
      </div>

      {message && <div className="badge badge-ok" style={{ padding: '0.6rem 0.9rem', marginBottom: '1rem' }}>{message}</div>}
      {error && <div className="badge badge-danger" style={{ padding: '0.6rem 0.9rem', marginBottom: '1rem' }}>{error}</div>}

      <div className="grid-2">
        <div className="card">
          <div className="eyebrow">NEW CORRIDOR DISPATCH</div>
          <h3 style={{ marginTop: 0 }}>Assign Monitored Hill Corridor Trip</h3>
          <form onSubmit={handleCreateTrip} style={{ display: 'grid', gap: '0.85rem' }}>
            <div className="grid-2" style={{ gap: '0.75rem' }}>
              <div>
                <label className="label">Verified Passenger Pass Code</label>
                <input
                  className="input mono"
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
                  {bookings.map((b) => (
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
                <input className="input mono" value={driverPhone} onChange={(e) => setDriverPhone(e.target.value)} required />
              </div>
              <div>
                <label className="label">Vehicle Reg. No.</label>
                <input className="input mono" value={vehicleNo} onChange={(e) => setVehicleNo(e.target.value)} required />
              </div>
            </div>

            <div style={{ background: 'var(--surface-alt)', border: '1px solid var(--border)', padding: '0.8rem', borderRadius: '0.6rem', fontSize: '0.83rem' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.4rem', flexWrap: 'wrap', gap: '0.4rem' }}>
                <strong>Corridor LineString ({waypoints.length} pts) — Click Map to Append</strong>
                <div style={{ display: 'flex', gap: '0.4rem' }}>
                  <button
                    type="button"
                    className="btn btn-outline"
                    style={{ padding: '0.22rem 0.55rem', fontSize: '0.75rem' }}
                    onClick={() => {
                      setSelectedTrip(null);
                      setWaypoints(CORRIDOR_PRESET);
                    }}
                  >
                    NH-6 Guwahati→Shillong
                  </button>
                  <button
                    type="button"
                    className="btn btn-outline"
                    style={{ padding: '0.22rem 0.55rem', fontSize: '0.75rem' }}
                    onClick={() => {
                      setSelectedTrip(null);
                      setWaypoints([]);
                    }}
                  >
                    Clear
                  </button>
                </div>
              </div>
              <code>
                {waypoints.map((p) => `[${p.lat}, ${p.lng}]`).join(' -> ') || 'Click map to plot at least 2 corridor points'}
              </code>
            </div>

            <button type="submit" className="btn" disabled={busy}>
              {busy ? 'Dispatching Vehicle...' : 'Start Monitored Corridor Trip'}
            </button>
          </form>
        </div>

        <div className="card" style={{ padding: 0, overflow: 'hidden', minHeight: 430 }}>
          <MapContainer center={[25.75, 91.82]} zoom={9} style={{ width: '100%', height: '100%', minHeight: 430 }}>
            <TileLayer attribution={TILE_ATTRIBUTION} url={TILE_URL} />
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
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.75rem', flexWrap: 'wrap', gap: '0.5rem' }}>
          <h3 style={{ margin: 0 }}>Fleet Monitored Trips ({trips.length})</h3>
          <button type="button" className="btn btn-outline" onClick={loadTrips}>
            Refresh Fleet
          </button>
        </div>
        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th>Passenger Pass</th>
                <th>Vehicle / Driver</th>
                <th>Driver Contact</th>
                <th>Status</th>
                <th>Last GPS Heartbeat</th>
                <th>Fleet Actions</th>
              </tr>
            </thead>
            <tbody>
              {trips.map((t) => (
                <tr key={t.tripId}>
                  <td><code>{t.touristCode || '—'}</code></td>
                  <td><strong className="mono">{t.vehicleNo}</strong> · {t.driverName}</td>
                  <td className="mono">{t.driverPhone}</td>
                  <td><StatusBadge status={t.status} /></td>
                  <td className="mono">{t.lastPingAt ? new Date(t.lastPingAt).toLocaleTimeString() : 'Awaiting GPS'}</td>
                  <td style={{ display: 'flex', gap: '0.4rem', flexWrap: 'wrap' }}>
                    <button
                      type="button"
                      className="btn btn-outline"
                      style={{ padding: '0.28rem 0.55rem', fontSize: '0.78rem' }}
                      onClick={() => setSelectedTrip(t)}
                    >
                      Focus Route
                    </button>
                    {t.status === 'ACTIVE' && (
                      <>
                        {DEMO_MODE && (
                          <button
                            type="button"
                            className="btn btn-outline"
                            style={{ padding: '0.28rem 0.55rem', fontSize: '0.78rem' }}
                            disabled={busy}
                            onClick={() => handleSimulateDrive(t.tripId)}
                          >
                            Simulate Drive (`P10`)
                          </button>
                        )}
                        <button
                          type="button"
                          className="btn"
                          style={{ padding: '0.28rem 0.55rem', fontSize: '0.78rem' }}
                          disabled={busy}
                          onClick={() => handleCompleteTrip(t.tripId)}
                        >
                          Complete &amp; Unlock Escrow
                        </button>
                      </>
                    )}
                  </td>
                </tr>
              ))}
              {trips.length === 0 && (
                <tr>
                  <td colSpan={6} style={{ textAlign: 'center', color: 'var(--muted)' }}>
                    No corridor trips dispatched yet. Verify a passenger pass or plot a route above.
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
