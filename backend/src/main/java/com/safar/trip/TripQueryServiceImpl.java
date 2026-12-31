package com.safar.trip;

import org.locationtech.jts.geom.Coordinate;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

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
        List<Trip> silentTrips = tripRepository.findByStatusOrderByStartedAtDesc("ACTIVE")
                .stream()
                .filter(t -> {
                    Instant ref = t.getLastPingAt() != null ? t.getLastPingAt() : t.getStartedAt();
                    return ref != null && ref.isBefore(cutoff);
                })
                .toList();
        if (silentTrips.isEmpty()) {
            return List.of();
        }

        Set<UUID> tripIds = silentTrips.stream().map(Trip::getId).collect(Collectors.toSet());
        Map<UUID, LocationPing> latestByTrip = latestPingsByTrip(tripIds, null);

        return silentTrips.stream()
                .map(t -> {
                    LocationPing last = latestByTrip.get(t.getId());
                    Double lat = null;
                    Double lng = null;
                    if (last != null && last.getPoint() != null) {
                        lat = last.getPoint().getY();
                        lng = last.getPoint().getX();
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

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, TripTelemetrySnapshot> getTelemetrySnapshots(Set<UUID> tripIds) {
        if (tripIds == null || tripIds.isEmpty()) {
            return Map.of();
        }
        List<Trip> trips = tripRepository.findAllById(tripIds);
        if (trips.isEmpty()) {
            return Map.of();
        }
        Map<UUID, Integer> counts = new HashMap<>();
        Map<UUID, LocationPing> latestByTrip = latestPingsByTrip(tripIds, counts);

        Map<UUID, TripTelemetrySnapshot> out = new LinkedHashMap<>(trips.size());
        for (Trip t : trips) {
            LocationPing last = latestByTrip.get(t.getId());
            int total = counts.getOrDefault(t.getId(), 0);
            Double speed = (last != null && last.getSpeedMps() != null) ? last.getSpeedMps().doubleValue() : null;
            Double lat = (last != null && last.getPoint() != null) ? last.getPoint().getY() : null;
            Double lng = (last != null && last.getPoint() != null) ? last.getPoint().getX() : null;
            out.put(t.getId(), new TripTelemetrySnapshot(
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
            ));
        }
        return out;
    }

    private Map<UUID, LocationPing> latestPingsByTrip(Set<UUID> tripIds, Map<UUID, Integer> countsOut) {
        List<LocationPing> pings = locationPingRepository.findByTripIdInOrderByRecordedAtDesc(tripIds);
        Map<UUID, LocationPing> latest = new HashMap<>();
        for (LocationPing p : pings) {
            UUID tid = p.getTripId();
            if (tid == null) continue;
            latest.putIfAbsent(tid, p);
            if (countsOut != null) {
                countsOut.merge(tid, 1, Integer::sum);
            }
        }
        return latest;
    }
}
