import { useCallback, useEffect, useState } from "react";
import { MapContainer, TileLayer } from "react-leaflet";
import "leaflet/dist/leaflet.css";
import RouteLayer from "../../components/RouteLayer";
import RiskZoneLayer from "../../components/RiskZoneLayer";
import { fetchOperatorTrips, fetchRiskZones } from "../../api/trackingApi";

export default function OperatorTripsPage() {
  const [trips, setTrips] = useState([]);
  const [zones, setZones] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  const loadData = useCallback(async () => {
    setLoading(true);
    setError("");
    try {
      const [tripData, zoneData] = await Promise.all([
        fetchOperatorTrips(),
        fetchRiskZones(),
      ]);
      setTrips(Array.isArray(tripData) ? tripData : []);
      setZones(Array.isArray(zoneData) ? zoneData : []);
    } catch (e) {
      setError(e.message || "Failed to load tracking data");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  return (
    <main style={{ padding: 20 }}>
      <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center" }}>
        <h1>Operator — Live Trips</h1>
        <button type="button" onClick={loadData} disabled={loading}>
          {loading ? "Refreshing..." : "Refresh"}
        </button>
      </div>
      {error && <p role="alert">{error}</p>}
      <p>
        Trips loaded: {trips.length} | Risk zones loaded: {zones.length}
      </p>
      <MapContainer
        center={[25.5788, 91.8933]}
        zoom={11}
        style={{ height: "65vh", width: "100%" }}
      >
        <TileLayer
          attribution="&copy; OpenStreetMap contributors"
          url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
        />
        {trips.map((trip) => (
          <RouteLayer
            key={trip.id}
            tripId={trip.id}
            status={trip.status}
            positions={trip.routeCoordinates ?? []}
          />
        ))}
        <RiskZoneLayer zones={zones} />
      </MapContainer>
    </main>
  );
}
