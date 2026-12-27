package com.safar.trip;

import java.time.Instant;
import java.util.UUID;

public record TripTelemetrySnapshot(
        UUID tripId,
        UUID touristId,
        String status,
        Instant startedAt,
        Instant lastPingAt,
        Instant offRouteSince,
        int totalPings,
        Double latestSpeedMps,
        Double latestLat,
        Double latestLng
) {
}
