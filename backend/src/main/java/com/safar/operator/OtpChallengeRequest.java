package com.safar.operator;

import jakarta.validation.constraints.NotBlank;

public record OtpChallengeRequest(
        @NotBlank String touristCode,
        String purpose
) {
}
