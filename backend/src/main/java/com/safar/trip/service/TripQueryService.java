package com.safar.trip.service;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TripQueryService {
    List<SilentTripView> findSilentActiveTrips(Duration silenceThreshold);
    Optional<TripTelemetrySnapshot> getTelemetrySnapshot(UUID tripId);

    record SilentTripView(UUID tripId, String status, long silentSeconds) {}
    record TripTelemetrySnapshot(UUID tripId, double latitude, double longitude,
                                 java.time.Instant lastRecordedAt) {}
}
