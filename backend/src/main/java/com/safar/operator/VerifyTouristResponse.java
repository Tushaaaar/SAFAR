package com.safar.operator;

import java.time.Instant;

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
