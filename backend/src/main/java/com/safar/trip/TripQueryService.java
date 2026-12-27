package com.safar.trip;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TripQueryService {
    List<SilentTripView> findSilentActiveTrips(Duration silenceThreshold);
    Optional<TripTelemetrySnapshot> getTelemetrySnapshot(UUID tripId);
}
