package com.safar.trip.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;

public record LocationPingRequest(
    @NotNull(message = "clientPingId is required")
    UUID clientPingId,
    UUID tripId,
    @NotNull(message = "lat is required")
    @DecimalMin(value = "-90.0", message = "lat must be >= -90.0")
    @DecimalMax(value = "90.0", message = "lat must be <= 90.0")
    Double lat,
    @NotNull(message = "lng is required")
    @DecimalMin(value = "-180.0", message = "lng must be >= -180.0")
    @DecimalMax(value = "180.0", message = "lng must be <= 180.0")
    Double lng,
    @DecimalMin(value = "0.0", message = "accuracyM must be >= 0")
    Double accuracyM,
    @DecimalMin(value = "0.0", message = "speedMps must be >= 0")
    Double speedMps,
    @NotNull(message = "recordedAt is required")
    Instant recordedAt
) {}
