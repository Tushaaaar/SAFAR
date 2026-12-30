package com.safar.trip;

import org.locationtech.jts.geom.Coordinate;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@Primary
public class TripQueryServiceImpl implements TripQueryService {

    private final TripRepository tripRepository;
    private final LocationPingRepository locationPingRepository;

    public TripQueryServiceImpl(TripRepository tripRepository,
                                LocationPingRepository locationPingRepository) {
        this.tripRepository = tripRepository;
        this.locationPingRepository = locationPingRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SilentTripView> findSilentActiveTrips(Duration silenceThreshold) {
        Instant cutoff = Instant.now().minus(silenceThreshold);
        return tripRepository.findByStatusOrderByStartedAtDesc("ACTIVE")
                .stream()
                .filter(t -> {
                    Instant ref = t.getLastPingAt() != null ? t.getLastPingAt() : t.getStartedAt();
                    return ref != null && ref.isBefore(cutoff);
                })
                .map(t -> {
                    Optional<LocationPing> lastOpt = locationPingRepository.findTopByTripIdOrderByRecordedAtDesc(t.getId());
                    Double lat = null;
                    Double lng = null;
                    if (lastOpt.isPresent() && lastOpt.get().getPoint() != null) {
                        lat = lastOpt.get().getPoint().getY();
                        lng = lastOpt.get().getPoint().getX();
                    } else if (t.getAssignedRoute() != null && t.getAssignedRoute().getNumPoints() > 0) {
                        Coordinate c = t.getAssignedRoute().getCoordinateN(0);
                        lat = c.y;
                        lng = c.x;
                    }
                    return new SilentTripView(
                            t.getId(),
                            t.getTouristId(),
                            t.getBookingId(),
                            t.getDriverName(),
                            t.getDriverPhone(),
                            t.getVehicleNo(),
                            t.getLastPingAt(),
                            lat,
                            lng
                    );
                })
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<TripTelemetrySnapshot> getTelemetrySnapshot(UUID tripId) {
        if (tripId == null) {
            return Optional.empty();
        }
        return tripRepository.findById(tripId).map(t -> {
            Optional<LocationPing> lastOpt = locationPingRepository.findTopByTripIdOrderByRecordedAtDesc(t.getId());
            int total = locationPingRepository.countByTripId(t.getId());
            Double speed = lastOpt.map(LocationPing::getSpeedMps).map(Float::doubleValue).orElse(null);
            Double lat = lastOpt.map(LocationPing::getPoint).map(org.locationtech.jts.geom.Point::getY).orElse(null);
            Double lng = lastOpt.map(LocationPing::getPoint).map(org.locationtech.jts.geom.Point::getX).orElse(null);
            return new TripTelemetrySnapshot(
                    t.getId(),
                    t.getTouristId(),
                    t.getStatus(),
                    t.getStartedAt(),
                    t.getLastPingAt(),
                    t.getOffRouteSince(),
                    total,
                    speed,
                    lat,
                    lng
            );
        });
    }
}
