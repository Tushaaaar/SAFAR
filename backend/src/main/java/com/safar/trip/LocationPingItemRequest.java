package com.safar.trip;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.UUID;

public record LocationPingItemRequest(
        @NotNull(message = "clientPingId is required") UUID clientPingId,
        UUID tripId,
        @DecimalMin(value = "-90.0", message = "lat must be >= -90")
        @DecimalMax(value = "90.0", message = "lat must be <= 90")
        double lat,
        @DecimalMin(value = "-180.0", message = "lng must be >= -180")
        @DecimalMax(value = "180.0", message = "lng must be <= 180")
        double lng,
        Float accuracyM,
        Float speedMps,
        @NotNull(message = "recordedAt is required") Instant recordedAt
) {
}
