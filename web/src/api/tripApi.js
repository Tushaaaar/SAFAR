import axiosClient from './axiosClient';

export async function createOperatorTrip(payload) {
  const res = await axiosClient.post('/api/operator/trips', payload);
  return res.data;
}

export async function fetchOperatorTrips(status = '') {
  const params = status ? { status } : {};
  const res = await axiosClient.get('/api/operator/trips', { params });
  return res.data;
}

export async function updateOperatorTripStatus(tripId, status) {
  const res = await axiosClient.patch(`/api/operator/trips/${tripId}`, { status });
  return res.data;
}

export async function simulateOperatorTripDrive(tripId) {
  const res = await axiosClient.post(`/api/operator/trips/${tripId}/simulate-drive`);
  return res.data;
}

export async function fetchActiveSafetyTrips() {
  const res = await axiosClient.get('/api/safety/trips/active');
  return res.data;
}

export async function fetchSafetyRiskZones() {
  const res = await axiosClient.get('/api/safety/risk-zones');
  return res.data;
}

export async function createSafetyRiskZone(payload) {
  const res = await axiosClient.post('/api/safety/risk-zones', payload);
  return res.data;
}
