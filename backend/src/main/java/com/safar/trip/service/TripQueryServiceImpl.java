package com.safar.trip.service;

import org.springframework.stereotype.Service;
import java.time.Duration;
import java.util.*;

@Service
public class TripQueryServiceImpl implements TripQueryService {
    // Day 1 contract stub. Implement queries after the shared PRD and trip schema are confirmed.
    @Override public List<SilentTripView> findSilentActiveTrips(Duration silenceThreshold) {
        return Collections.emptyList();
    }
    @Override public Optional<TripTelemetrySnapshot> getTelemetrySnapshot(UUID tripId) {
        return Optional.empty();
    }
}
