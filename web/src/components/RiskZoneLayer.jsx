import { Polygon, Popup } from "react-leaflet";

export default function RiskZoneLayer({ zones = [] }) {
  return zones.map((zone) => {
    const positions = zone.coordinates ?? [];
    if (!zone.id || !Array.isArray(positions) || positions.length < 3) return null;
    return (
      <Polygon
        key={zone.id}
        positions={positions}
        pathOptions={{ color: "#c62828", fillColor: "#ef5350", fillOpacity: 0.22 }}
      >
        <Popup>
          <div>
            <strong>{zone.name ?? "Risk zone"}</strong>
            {zone.severity && <div>Severity: {zone.severity}</div>}
          </div>
        </Popup>
      </Polygon>
    );
  });
}
