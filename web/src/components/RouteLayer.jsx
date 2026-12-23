import { Polyline, Popup } from "react-leaflet";

export default function RouteLayer({ positions = [], tripId, status }) {
  if (!Array.isArray(positions) || positions.length < 2) return null;
  const color = status === "SILENT" ? "#d32f2f" : "#1769aa";
  return (
    <Polyline positions={positions} pathOptions={{ color, weight: 5 }}>
      {(tripId || status) && (
        <Popup>
          <div>
            {tripId && <div>Trip: {tripId}</div>}
            {status && <div>Status: {status}</div>}
          </div>
        </Popup>
      )}
    </Polyline>
  );
}
