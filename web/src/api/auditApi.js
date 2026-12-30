import axiosClient from './axiosClient';

export async function verifyBlockchainTourist(touristCode) {
  const res = await axiosClient.get(
    `/api/safety/blockchain/verify/${encodeURIComponent(touristCode.trim())}`
  );
  return res.data;
}

export async function assessTouristAnomaly(touristCode) {
  const res = await axiosClient.get(
    `/api/safety/anomaly/${encodeURIComponent(touristCode.trim())}`
  );
  return res.data;
}

export async function fetchAuditTouristDirectory() {
  const res = await axiosClient.get('/api/safety/booth/tourists');
  return res.data;
}
