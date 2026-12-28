package com.safar.trip;

import jakarta.validation.constraints.NotBlank;

public record UpdateTripStatusRequest(
        @NotBlank String status
) {
}
