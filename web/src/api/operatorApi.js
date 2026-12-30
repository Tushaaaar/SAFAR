import axiosClient from './axiosClient';

export const SEED_VERIFIED_QR =
  'SAFAR-2026-0001.1830297599.b9LymKZFTWrd_rGtgcQyR4xCwjEKH_tiso5Z5wH4GjM';

export async function verifyTouristPayload({ qrOrCode, actionType = 'GENERAL_VERIFY' }) {
  const res = await axiosClient.post('/api/operator/verify', {
    qrOrCode,
    actionType,
  });
  return res.data;
}

export async function fetchRecentVerifications() {
  const res = await axiosClient.get('/api/operator/verifications');
  return res.data;
}

export async function requestBikeOtpChallenge({ touristCode, purpose = 'BIKE_RENTAL' }) {
  const res = await axiosClient.post('/api/operator/otp/request', {
    touristCode,
    purpose,
  });
  return res.data;
}

export async function verifyBikeOtpChallenge({ challengeId, otpCode }) {
  const res = await axiosClient.post('/api/operator/otp/verify', {
    challengeId,
    otpCode,
  });
  return res.data;
}

export async function fetchForm3(touristCode) {
  const res = await axiosClient.get(`/api/operator/form3/${encodeURIComponent(touristCode)}`);
  return res.data;
}
