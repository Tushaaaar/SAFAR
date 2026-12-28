package com.safar.operator;

import java.time.Instant;
import java.util.UUID;

public record TouristActiveOtpResponse(
        UUID challengeId,
        String purpose,
        String otpCode,
        Instant expiresAt,
        int attemptsUsed,
        int maxAttempts
) {
}
