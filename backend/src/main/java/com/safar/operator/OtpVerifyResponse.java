package com.safar.operator;

import java.util.UUID;

public record OtpVerifyResponse(
        boolean verified,
        String status,
        UUID challengeId,
        UUID touristId,
        int remainingAttempts
) {
}
