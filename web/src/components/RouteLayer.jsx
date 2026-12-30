import React from 'react';
import { CircleMarker, Polyline, Popup } from 'react-leaflet';

export default function RouteLayer({ trip, telemetry }) {
  if (!trip || !Array.isArray(trip.route) || trip.route.length < 2) {
    return null;
  }

  const positions = trip.route
    .filter((pt) => typeof pt.lat === 'number' && typeof pt.lng === 'number')
    .map((pt) => [pt.lat, pt.lng]);

  if (positions.length < 2) {
    return null;
  }

  const isOffRoute = Boolean(trip.offRouteSince || telemetry?.offRouteSince);
  const liveLat = telemetry?.latestLat ?? positions[positions.length - 1][0];
  const liveLng = telemetry?.latestLng ?? positions[positions.length - 1][1];

  return (
    <>
      <Polyline
        positions={positions}
        pathOptions={{
          color: isOffRoute ? '#dc2626' : '#0f766e',
          weight: 4,
          dashArray: isOffRoute ? '8 6' : undefined,
          opacity: 0.85,
        }}
      >
        <Popup>
          <strong>Assigned Corridor Route</strong>
          <br />
          Tourist: {trip.touristCode || '—'}
          <br />
          Vehicle: {trip.vehicleNo} ({trip.driverName || 'Driver'})
          <br />
          Phone: {trip.driverPhone}
        </Popup>
      </Polyline>

      <CircleMarker
        center={[liveLat, liveLng]}
        radius={7}
        pathOptions={{
          color: isOffRoute ? '#b91c1c' : '#0f766e',
          fillColor: isOffRoute ? '#ef4444' : '#14b8a6',
          fillOpacity: 0.95,
        }}
      >
        <Popup>
          <strong>Live Cab Telemetry</strong>
          <br />
          Vehicle: {trip.vehicleNo} · Tourist: {trip.touristCode || '—'}
          <br />
          Pings: {telemetry?.totalPings ?? 0} · Status: {isOffRoute ? 'OFF ROUTE' : trip.status}
        </Popup>
      </CircleMarker>
    </>
  );
}
