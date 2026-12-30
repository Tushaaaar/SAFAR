import axiosClient from './axiosClient';

export async function fetchPublicListings(category = '') {
  const params = category && category !== 'ALL' ? { category } : {};
  const res = await axiosClient.get('/api/marketplace/listings', { params });
  return res.data;
}

export async function fetchOperatorListings() {
  const res = await axiosClient.get('/api/operator/listings');
  return res.data;
}

export async function createOperatorListing(payload) {
  const res = await axiosClient.post('/api/operator/listings', payload);
  return res.data;
}

export async function fetchOperatorBookings(status = '') {
  const params = status ? { status } : {};
  const res = await axiosClient.get('/api/operator/bookings', { params });
  return res.data;
}

export async function fetchTouristBookings() {
  const res = await axiosClient.get('/api/tourist/bookings');
  return res.data;
}

export async function createTouristBooking({ listingId, units = 1 }) {
  const res = await axiosClient.post('/api/tourist/bookings', {
    listingId,
    units: Number(units) || 1,
  });
  return res.data;
}

export async function verifyTouristBookingPayment(bookingId, proof) {
  const res = await axiosClient.post(`/api/tourist/bookings/${bookingId}/verify-payment`, proof);
  return res.data;
}

export async function fetchTouristSelfProfile() {
  const res = await axiosClient.get('/api/tourist/id');
  return res.data;
}

export async function updateTouristConsent(trackingConsent) {
  const res = await axiosClient.patch('/api/tourist/consent', { trackingConsent });
  return res.data;
}

export async function updateTouristPins({ currentSafePin, newSafePin, newDistressPin }) {
  const res = await axiosClient.put('/api/tourist/pins', {
    currentSafePin,
    newSafePin,
    newDistressPin,
  });
  return res.data;
}

export async function fetchTouristActiveOtp() {
  const res = await axiosClient.get('/api/tourist/otps/active');
  if (res.status === 204 || !res.data) return null;
  return res.data;
}

export async function triggerTouristSos({ type, lat = 25.5788, lng = 91.8933, note = '' }) {
  const res = await axiosClient.post('/api/tourist/sos', { type, lat, lng, note });
  return res.data;
}

export async function fetchTouristAlerts() {
  const res = await axiosClient.get('/api/tourist/alerts');
  return res.data;
}

export async function acknowledgeTouristAlertPin(incidentId, pin) {
  const res = await axiosClient.post(`/api/tourist/alerts/${incidentId}/ack-pin`, { pin });
  return res.data;
}
