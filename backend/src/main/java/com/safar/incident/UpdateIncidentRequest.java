package com.safar.incident;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateIncidentRequest(
        @NotBlank String status,
        @Size(max = 64) String assignedUnit,
        @Size(max = 500) String note
) {
}
