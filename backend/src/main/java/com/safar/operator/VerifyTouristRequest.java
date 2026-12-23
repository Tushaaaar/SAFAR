package com.safar.operator;

public record VerifyTouristRequest(
        String qrPayload,
        String touristCode,
        String actionType
) {
}
