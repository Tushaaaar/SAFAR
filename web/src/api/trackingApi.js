const API_BASE = import.meta.env.VITE_API_BASE_URL ?? "";

export async function fetchOperatorTrips() {
  const response = await fetch(`${API_BASE}/api/operator/trips`, {
    headers: { Accept: "application/json" },
    credentials: "include",
  });
  if (!response.ok) throw new Error(`Unable to load trips (${response.status})`);
  return response.json();
}

export async function fetchRiskZones() {
  const response = await fetch(`${API_BASE}/api/risk-zones`, {
    headers: { Accept: "application/json" },
    credentials: "include",
  });
  if (!response.ok) throw new Error(`Unable to load risk zones (${response.status})`);
  return response.json();
}
