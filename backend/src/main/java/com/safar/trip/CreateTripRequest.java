package com.safar.trip;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record CreateTripRequest(
        @NotBlank String touristCode,
        UUID bookingId,
        @Size(max = 100) String driverName,
        @NotBlank @Size(max = 24) String driverPhone,
        @NotBlank @Size(max = 24) String vehicleNo,
        @NotEmpty @Size(min = 2, message = "Assigned route requires at least 2 waypoints") List<@Valid LatLngDto> route
) {
}
