package com.safar.trip;

import org.locationtech.jts.geom.Coordinate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@Profile({"dev", "demo", "default"})
public class TripSimulationService {

    private final TripRepository tripRepository;
    private final LocationIngestionService locationIngestionService;
    private final long deviationSeconds;

    public TripSimulationService(
            TripRepository tripRepository,
            LocationIngestionService locationIngestionService,
            @Value("${safar.deviation.seconds:120}") long deviationSeconds
    ) {
        this.tripRepository = tripRepository;
        this.locationIngestionService = locationIngestionService;
        this.deviationSeconds = deviationSeconds;
    }

    @Transactional
    public SimulateDriveResponse simulateDrive(UUID tripId, UUID operatorUserId) {
        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Trip not found"));

        Coordinate[] coords = trip.getAssignedRoute().getCoordinates();
        Coordinate start = coords[0];
        Coordinate mid = coords[coords.length / 2];

        Instant base = Instant.now().minusSeconds(deviationSeconds + 30L);
        List<LocationPingItemRequest> pings = new ArrayList<>(4);

        // 1) Normal on-route ping
        pings.add(new LocationPingItemRequest(
                UUID.randomUUID(), tripId, start.y, start.x, 8.0f, 13.5f, base
        ));
        // 2) ~650m East off-route start (+0.0066 deg longitude at ~25.5N ≈ 660m)
        pings.add(new LocationPingItemRequest(
                UUID.randomUUID(), tripId, mid.y, mid.x + 0.0066, 9.0f, 14.0f, base.plusSeconds(10)
        ));
        // 3) Sustained ~650m off-route beyond safar.deviation.seconds -> triggers ROUTE_DEVIATION
        pings.add(new LocationPingItemRequest(
                UUID.randomUUID(), tripId, mid.y + 0.0005, mid.x + 0.0066, 9.5f, 14.2f, base.plusSeconds(10 + deviationSeconds + 5)
        ));
        // 4) Mawkdok Gorge Landslide Risk Zone interior (25.4350, 91.8000) -> triggers RISK_ZONE
        pings.add(new LocationPingItemRequest(
                UUID.randomUUID(), tripId, 25.4350, 91.8000, 10.0f, 11.0f, Instant.now()
        ));

        LocationIngestResponse res = locationIngestionService.ingestBatch(
                trip.getTouristId(),
                new LocationBatchRequest(trip.getTouristId(), null, pings)
        );
        return new SimulateDriveResponse(tripId, res.accepted(), res.latestRecordedAt(), "ON_ROUTE_THEN_650M_DEVIATION_AND_MAWKDOK_RISK_ZONE");
    }
}
