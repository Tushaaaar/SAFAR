package com.safar.trip;

import java.time.Instant;
import java.util.UUID;

public record SilentTripView(
        UUID tripId,
        UUID touristId,
        UUID bookingId,
        String driverName,
        String driverPhone,
        String vehicleNo,
        Instant lastPingAt,
        Double lastLat,
        Double lastLng
) {
}
