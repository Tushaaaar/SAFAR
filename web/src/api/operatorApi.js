import axiosClient from './axiosClient.js';
import mockVerifyData from '../mocks/mockVerify.json';

const USE_MOCKS = String(import.meta.env.VITE_USE_MOCKS ?? 'true').toLowerCase() === 'true';

function parseVerifyInput(input) {
  const raw = String(input || '').trim();
  const isSignedQr = raw.includes('.');
  return {
    isSignedQr,
    qrPayload: isSignedQr ? raw : null,
    touristCode: isSignedQr ? null : raw,
    verificationMethod: isSignedQr ? 'QR_SIGNED' : 'MANUAL_CODE',
    extractedCode: (isSignedQr ? raw.split('.')[0] : raw).trim().toUpperCase(),
  };
}

function evaluateMockVerification(parsed) {
  const match = mockVerifyData.profiles[parsed.extractedCode];
  if (match) {
    return {
      valid: match.valid,
      reason: match.reason,
      touristCode: match.touristCode,
      fullName: match.fullName,
      photoUrl: match.photoUrl,
      status: match.status,
      expiresAt: match.expiresAt,
      verificationMethod: parsed.verificationMethod,
    };
  }

  return {
    valid: false,
    reason: 'NOT_FOUND',
    touristCode: parsed.extractedCode || 'UNKNOWN',
    fullName: null,
    photoUrl: null,
    status: 'UNKNOWN',
    expiresAt: null,
    verificationMethod: parsed.verificationMethod,
  };
}

export async function verifyTourist({ input, qrPayload = null, touristCode = null, actionType = 'HOTEL_CHECKIN' }) {
  const parsed = parseVerifyInput(input ?? qrPayload ?? touristCode);
  if (USE_MOCKS) {
    await new Promise((resolve) => setTimeout(resolve, 220));
    return evaluateMockVerification(parsed);
  }

  const response = await axiosClient.post('/api/operator/verify', {
    qrPayload: parsed.qrPayload,
    touristCode: parsed.touristCode,
    actionType,
  });
  return response.data;
}
