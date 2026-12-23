import axiosClient from './axiosClient.js';
import mockVerifyData from '../mocks/mockVerify.json';

const USE_MOCKS = String(import.meta.env.VITE_USE_MOCKS ?? 'true').toLowerCase() === 'true';

function evaluateMockVerification({ qrPayload, touristCode }) {
  const rawInput = (qrPayload || touristCode || '').trim();
  const hasSignedQrDelimiter = rawInput.includes('.');
  const verificationMethod = hasSignedQrDelimiter ? 'QR_SIGNED' : 'MANUAL_CODE';
  const extractedCode = (hasSignedQrDelimiter ? rawInput.split('.')[0] : rawInput).trim().toUpperCase();

  const match = mockVerifyData.profiles[extractedCode];
  if (match) {
    return {
      valid: match.valid,
      reason: match.reason,
      touristCode: match.touristCode,
      fullName: match.fullName,
      photoUrl: match.photoUrl,
      status: match.status,
      expiresAt: match.expiresAt,
      verificationMethod,
    };
  }

  return {
    valid: false,
    reason: 'NOT_FOUND',
    touristCode: extractedCode || 'UNKNOWN',
    fullName: null,
    photoUrl: null,
    status: 'UNKNOWN',
    expiresAt: null,
    verificationMethod,
  };
}

export async function verifyTourist({ qrPayload = null, touristCode = null, actionType = 'HOTEL_CHECKIN' }) {
  if (USE_MOCKS) {
    await new Promise((resolve) => setTimeout(resolve, 220));
    return evaluateMockVerification({ qrPayload, touristCode });
  }

  const response = await axiosClient.post('/api/operator/verify', {
    qrPayload,
    touristCode,
    actionType,
  });
  return response.data;
}

export async function verifyTouristByCode(code) {
  if (USE_MOCKS) {
    await new Promise((resolve) => setTimeout(resolve, 220));
    return evaluateMockVerification({ touristCode: code });
  }

  const response = await axiosClient.get(`/api/operator/verify/${encodeURIComponent(code.trim())}`);
  return response.data;
}
