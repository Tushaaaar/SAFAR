import React from 'react';
import { Polygon, Popup } from 'react-leaflet';

const COLORS_BY_SEVERITY = {
  HIGH: { stroke: '#dc2626', fill: '#ef4444' },
  MEDIUM: { stroke: '#d97706', fill: '#f59e0b' },
  LOW: { stroke: '#0f766e', fill: '#14b8a6' },
};

export default function RiskZoneLayer({ zones = [] }) {
  if (!Array.isArray(zones) || zones.length === 0) {
    return null;
  }

  return (
    <>
      {zones.map((zone) => {
        if (!Array.isArray(zone.boundary) || zone.boundary.length < 3) {
          return null;
        }
        const positions = zone.boundary
          .filter((pt) => typeof pt.lat === 'number' && typeof pt.lng === 'number')
          .map((pt) => [pt.lat, pt.lng]);
        if (positions.length < 3) {
          return null;
        }
        const palette = COLORS_BY_SEVERITY[String(zone.severity || '').toUpperCase()] || COLORS_BY_SEVERITY.MEDIUM;

        return (
          <Polygon
            key={zone.id}
            positions={positions}
            pathOptions={{
              color: palette.stroke,
              fillColor: palette.fill,
              fillOpacity: 0.22,
              weight: 2,
            }}
          >
            <Popup>
              <strong>Risk Zone: {zone.name}</strong>
              <br />
              Severity: {zone.severity}
              <br />
              Auto-triggers <code>RISK_ZONE</code> alert on PostGIS entry (`ST_Intersects`).
            </Popup>
          </Polygon>
        );
      })}
    </>
  );
}
