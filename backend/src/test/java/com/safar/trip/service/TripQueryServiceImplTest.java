package com.safar.trip.service;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TripQueryServiceImplTest {

    private final TripQueryService service = new TripQueryServiceImpl();

    @Test
    void day1StubReturnsEmptyResults() {
        assertTrue(service.findSilentActiveTrips(Duration.ofMinutes(5)).isEmpty());
        assertTrue(service.getTelemetrySnapshot(UUID.randomUUID()).isEmpty());
    }
}
