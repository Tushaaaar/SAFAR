package com.safar.trip;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface TripQueryService {
    List<SilentTripView> findSilentActiveTrips(Duration silenceThreshold);
    Optional<TripTelemetrySnapshot> getTelemetrySnapshot(UUID tripId);

    default Map<UUID, TripTelemetrySnapshot> getTelemetrySnapshots(Set<UUID> tripIds) {
        if (tripIds == null || tripIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, TripTelemetrySnapshot> out = new LinkedHashMap<>();
        for (UUID id : tripIds) {
            getTelemetrySnapshot(id).ifPresent(snap -> out.put(id, snap));
        }
        return out;
    }
}
