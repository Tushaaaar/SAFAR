package com.safar.trip;

import com.safar.geofence.GeoFenceService;
import com.safar.touristid.TouristInternalView;
import com.safar.touristid.TouristLookupService;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class LocationIngestionService {

    public static final int WGS84_SRID = 4326;
    private static final GeometryFactory GEOMETRY_FACTORY =
            new GeometryFactory(new PrecisionModel(), WGS84_SRID);

    private final LocationPingRepository locationPingRepository;
    private final TripRepository tripRepository;
    private final TouristLookupService touristLookupService;
    private final DeviationTracker deviationTracker;
    private final GeoFenceService geoFenceService;

    public LocationIngestionService(LocationPingRepository locationPingRepository,
                                    TripRepository tripRepository,
                                    TouristLookupService touristLookupService) {
        this(locationPingRepository, tripRepository, touristLookupService, (DeviationTracker) null, (GeoFenceService) null);
    }

    public LocationIngestionService(LocationPingRepository locationPingRepository,
                                    TripRepository tripRepository,
                                    TouristLookupService touristLookupService,
                                    DeviationTracker deviationTracker,
                                    GeoFenceService geoFenceService) {
        this.locationPingRepository = locationPingRepository;
        this.tripRepository = tripRepository;
        this.touristLookupService = touristLookupService;
        this.deviationTracker = deviationTracker;
        this.geoFenceService = geoFenceService;
    }

    @Autowired
    public LocationIngestionService(LocationPingRepository locationPingRepository,
                                    TripRepository tripRepository,
                                    TouristLookupService touristLookupService,
                                    Optional<DeviationTracker> deviationTracker,
                                    Optional<GeoFenceService> geoFenceService) {
        this(locationPingRepository, tripRepository, touristLookupService,
                deviationTracker.orElse(null), geoFenceService.orElse(null));
    }

    @Transactional
    public LocationIngestResponse ingestBatch(UUID fallbackUserId, LocationBatchRequest request) {
        UUID resolvedTouristId = resolveAndValidateTouristConsent(fallbackUserId, request);

        List<LocationPingItemRequest> sorted = request.pings().stream()
                .sorted(Comparator.comparing(LocationPingItemRequest::recordedAt))
                .toList();

        int accepted = 0;
        int duplicates = 0;
        Instant latestRecordedAt = null;

        for (LocationPingItemRequest item : sorted) {
            if (locationPingRepository.existsByClientPingId(item.clientPingId())) {
                duplicates++;
                continue;
            }

            // Spatial rule: JTS Coordinate constructor order is STRICTLY (longitude, latitude) with SRID 4326!
            Point point = GEOMETRY_FACTORY.createPoint(new Coordinate(item.lng(), item.lat()));
            point.setSRID(WGS84_SRID);

            LocationPing ping = new LocationPing(
                    item.clientPingId(),
                    item.tripId(),
                    resolvedTouristId,
                    point,
                    item.accuracyM(),
                    item.speedMps(),
                    item.recordedAt()
            );
            locationPingRepository.save(ping);
            accepted++;

            if (latestRecordedAt == null || item.recordedAt().isAfter(latestRecordedAt)) {
                latestRecordedAt = item.recordedAt();
            }

            if (geoFenceService != null && (item.accuracyM() == null || item.accuracyM() <= DeviationTracker.MAX_USABLE_ACCURACY_METERS)) {
                geoFenceService.evaluatePoint(resolvedTouristId, item.tripId(), point);
            }

            if (item.tripId() != null) {
                tripRepository.findById(item.tripId()).ifPresent(trip -> {
                    if (trip.getLastPingAt() == null || item.recordedAt().isAfter(trip.getLastPingAt())) {
                        trip.setLastPingAt(item.recordedAt());
                        tripRepository.save(trip);
                    }
                    if (deviationTracker != null) {
                        deviationTracker.evaluatePing(trip, ping);
                    }
                });
            }
        }

        return new LocationIngestResponse(sorted.size(), accepted, duplicates, latestRecordedAt);
    }

    private UUID resolveAndValidateTouristConsent(UUID fallbackUserId, LocationBatchRequest request) {
        Optional<TouristInternalView> profileOpt = Optional.empty();
        if (request.touristId() != null) {
            profileOpt = touristLookupService.findById(request.touristId());
        } else if (request.touristCode() != null && !request.touristCode().isBlank()) {
            profileOpt = touristLookupService.findByCode(request.touristCode());
        } else if (fallbackUserId != null) {
            profileOpt = touristLookupService.findById(fallbackUserId);
        }

        if (profileOpt.isPresent()) {
            TouristInternalView view = profileOpt.get();
            if (!view.trackingConsent()) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tracking consent is disabled for this Digital Tourist ID");
            }
            return view.id();
        }

        if (request.touristId() != null) {
            return request.touristId();
        }
        return fallbackUserId;
    }
}
