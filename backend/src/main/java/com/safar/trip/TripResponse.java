package com.safar.trip;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record TripResponse(
        UUID tripId,
        UUID touristId,
        String touristCode,
        UUID operatorUserId,
        UUID bookingId,
        String driverName,
        String driverPhone,
        String vehicleNo,
        String status,
        Instant startedAt,
        Instant endedAt,
        Instant lastPingAt,
        Instant offRouteSince,
        List<LatLngDto> route
) {
}
