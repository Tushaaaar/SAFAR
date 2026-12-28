package com.safar.geofence;

import com.safar.trip.LatLngDto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record RiskZoneDto(
        UUID id,
        String name,
        String severity,
        boolean active,
        List<LatLngDto> boundary,
        Instant createdAt
) {
}
