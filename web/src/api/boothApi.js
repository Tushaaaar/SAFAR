import axiosClient from './axiosClient';

export async function issueTouristJson(payload) {
  const res = await axiosClient.post('/api/safety/booth/tourists', payload);
  return res.data;
}

export async function issueTouristMultipart(payload, photoFile) {
  const formData = new FormData();
  formData.append('data', new Blob([JSON.stringify(payload)], { type: 'application/json' }));
  if (photoFile) {
    formData.append('photo', photoFile);
  }
  const res = await axiosClient.post('/api/safety/booth/tourists', formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
  });
  return res.data;
}

export async function listBoothTourists(query = '') {
  const params = query && query.trim() ? { q: query.trim() } : {};
  const res = await axiosClient.get('/api/safety/booth/tourists', { params });
  return res.data;
}

export async function updateBoothTouristStatus(touristCode, status) {
  const res = await axiosClient.patch(
    `/api/safety/booth/tourists/${encodeURIComponent(touristCode)}/status`,
    { status }
  );
  return res.data;
}

export async function triggerBoothOutboxSync() {
  const res = await axiosClient.post('/api/safety/booth/tourists/outbox-sync');
  return res.data;
}

export async function fetchProtectedPhotoBlobUrl(photoUrl) {
  if (!photoUrl) return null;
  const res = await axiosClient.get(photoUrl, { responseType: 'blob' });
  return URL.createObjectURL(res.data);
}
