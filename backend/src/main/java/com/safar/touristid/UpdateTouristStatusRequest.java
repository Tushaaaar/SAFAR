package com.safar.touristid;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateTouristStatusRequest(
        @NotBlank String status,
        @Size(max = 200) String reason
) {
}
