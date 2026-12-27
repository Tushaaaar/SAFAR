package com.safar.operator;

import java.time.Instant;

/**
 * SEC-1 Zero-PII Contract: Strictly 8 masked fields.
 * Never add Aadhaar, Passport, phone, emergencyContact, or docBlindIndex here.
 */
public record VerifyTouristResponse(
        boolean valid,
        String reason,
        String touristCode,
        String fullName,
        String photoUrl,
        String status,
        Instant expiresAt,
        String verificationMethod
) {
}
