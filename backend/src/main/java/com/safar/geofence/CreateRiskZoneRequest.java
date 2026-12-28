package com.safar.geofence;

import com.safar.trip.LatLngDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateRiskZoneRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank String severity,
        @NotEmpty @Size(min = 3, message = "Polygon boundary requires at least 3 vertices") List<@Valid LatLngDto> boundary
) {
}
