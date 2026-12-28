package com.safar.operator;

import java.time.Instant;
import java.util.UUID;

public record OtpChallengeResponse(
        UUID challengeId,
        String touristCode,
        String purpose,
        Instant expiresAt,
        int maxAttempts,
        String status
) {
}
