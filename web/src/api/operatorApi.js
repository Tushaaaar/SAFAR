import axiosClient from './axiosClient';

export const SEED_VERIFIED_QR = 'SAFAR-2026-0001.1830297599.b9LymKZFTWrd_rGtgcQyR4xCwjEKH_tiso5Z5wH4GjM';

export async function verifyTouristPayload({ qrOrCode, actionType = 'GENERAL_VERIFY' }) {
  const res = await axiosClient.post('/api/operator/verify', {
    qrOrCode,
    actionType,
  });
  return res.data;
}
