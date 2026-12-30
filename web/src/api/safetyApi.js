import axiosClient from './axiosClient';

export async function triggerDevTestAlert(payload = {}) {
  const res = await axiosClient.post('/api/dev/test-alert', payload);
  return res.data;
}

export async function fetchSafetyIncidents(statusCsv = '') {
  const params = statusCsv ? { status: statusCsv } : {};
  const res = await axiosClient.get('/api/safety/incidents', { params });
  return res.data;
}

export async function fetchSafetyIncidentDetail(incidentId) {
  const res = await axiosClient.get(`/api/safety/incidents/${incidentId}`);
  return res.data;
}

export async function verifyIncidentPinByOfficer(incidentId, pin) {
  const res = await axiosClient.post(`/api/safety/incidents/${incidentId}/verify-pin`, { pin });
  return res.data;
}

export async function updateSafetyIncident(incidentId, payload) {
  const res = await axiosClient.patch(`/api/safety/incidents/${incidentId}`, payload);
  return res.data;
}
