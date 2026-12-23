package com.safar.trip.service;

import com.safar.trip.dto.LocationBatchRequest;
import com.safar.trip.dto.LocationPingRequest;
import com.safar.trip.entity.LocationPing;
import com.safar.trip.repository.LocationPingRepository;
import com.safar.trip.repository.TripRepository;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Comparator;
import java.util.List;

@Service
public class LocationService {
    private final LocationPingRepository repository;
    private final TripRepository tripRepository;
    private final TrackingConsentProvider consentProvider;
    private final GeometryFactory geometryFactory =
        new GeometryFactory(new PrecisionModel(), 4326);

    public LocationService(LocationPingRepository repository,
                           TripRepository tripRepository,
                           TrackingConsentProvider consentProvider) {
        this.repository = repository;
        this.tripRepository = tripRepository;
        this.consentProvider = consentProvider;
    }

    public record IngestResult(int received, int saved, int duplicates) {}

    @Transactional
    public IngestResult ingest(LocationBatchRequest request) {
        if (!consentProvider.isTrackingAllowed()) {
            throw new TrackingConsentDeniedException("Tracking consent is disabled");
        }
        List<LocationPingRequest> sorted = request.pings().stream()
            .sorted(Comparator.comparing(LocationPingRequest::recordedAt))
            .toList();

        int saved = 0;
        int duplicates = 0;
        for (LocationPingRequest ping : sorted) {
            if (repository.existsByClientPingId(ping.clientPingId())) {
                duplicates++;
                continue;
            }
            // JTS uses x=longitude and y=latitude with SRID 4326.
            Point point = geometryFactory.createPoint(new Coordinate(ping.lng(), ping.lat()));
            point.setSRID(4326);
            try {
                repository.save(new LocationPing(
                    ping.clientPingId(),
                    ping.tripId(),
                    ping.recordedAt(),
                    ping.accuracyM(),
                    ping.speedMps(),
                    point
                ));
                if (ping.tripId() != null) {
                    tripRepository.updateLastPingAtIfGreater(ping.tripId(), ping.recordedAt());
                }
                saved++;
            } catch (DataIntegrityViolationException ex) {
                duplicates++;
            }
        }
        return new IngestResult(sorted.size(), saved, duplicates);
    }
}
