package com.safar.operator;

import jakarta.validation.constraints.NotBlank;

public record VerifyTouristRequest(
        @NotBlank(message = "qrOrCode is required") String qrOrCode,
        String actionType
) {
}
