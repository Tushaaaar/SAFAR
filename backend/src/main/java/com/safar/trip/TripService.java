package com.safar.trip;

import com.safar.marketplace.BookingQueryService;
import com.safar.touristid.TouristInternalView;
import com.safar.touristid.TouristLookupService;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class TripService {

    private static final GeometryFactory GEOMETRY_FACTORY = new GeometryFactory(new PrecisionModel(), 4326);
    private static final Set<String> TERMINAL_STATUSES = Set.of("COMPLETED", "CANCELLED");

    private final TripRepository tripRepository;
    private final TouristLookupService touristLookupService;
    private final BookingQueryService bookingQueryService;

    public TripService(TripRepository tripRepository,
                       TouristLookupService touristLookupService,
                       BookingQueryService bookingQueryService) {
        this.tripRepository = tripRepository;
        this.touristLookupService = touristLookupService;
        this.bookingQueryService = bookingQueryService;
    }

    @Transactional
    public TripResponse createTrip(UUID operatorUserId, CreateTripRequest request) {
        if (request.route() == null || request.route().size() < 2) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Assigned route requires at least 2 coordinates");
        }

        TouristInternalView tourist = touristLookupService.findByCode(request.touristCode().trim())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tourist ID not found"));
        if (!"ACTIVE".equalsIgnoreCase(tourist.status())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tourist Digital ID is not ACTIVE");
        }

        // Spatial invariant: JTS Coordinate constructor order is strictly (longitude, latitude) with SRID 4326
        Coordinate[] coords = request.route().stream()
                .map(wp -> new Coordinate(wp.lng(), wp.lat()))
                .toArray(Coordinate[]::new);
        LineString routeLine = GEOMETRY_FACTORY.createLineString(coords);
        routeLine.setSRID(4326);

        Trip trip = new Trip(
                UUID.randomUUID(),
                tourist.id(),
                operatorUserId,
                request.bookingId(),
                request.driverName() != null ? request.driverName().trim() : null,
                request.driverPhone().trim(),
                request.vehicleNo().trim().toUpperCase(Locale.ROOT),
                routeLine
        );
        tripRepository.save(trip);

        if (request.bookingId() != null) {
            bookingQueryService.attachTripToBooking(request.bookingId(), trip.getId(), operatorUserId);
        }

        return toResponse(trip, tourist.touristCode());
    }

    @Transactional(readOnly = true)
    public List<TripResponse> listOperatorTrips(UUID operatorUserId, String statusFilter) {
        List<Trip> rows = tripRepository.findByOperatorUserIdOrderByStartedAtDesc(operatorUserId);
        if (statusFilter != null && !statusFilter.isBlank()) {
            String upper = statusFilter.trim().toUpperCase(Locale.ROOT);
            rows = rows.stream().filter(t -> upper.equalsIgnoreCase(t.getStatus())).toList();
        }
        return rows.stream()
                .map(t -> {
                    String code = touristLookupService.findById(t.getTouristId())
                            .map(TouristInternalView::touristCode)
                            .orElse(null);
                    return toResponse(t, code);
                })
                .toList();
    }

    @Transactional
    public TripResponse updateTripStatus(UUID tripId, UUID operatorUserId, UpdateTripStatusRequest request) {
        String target = request.status().trim().toUpperCase(Locale.ROOT);
        if (!TERMINAL_STATUSES.contains(target)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Trip status transition must be COMPLETED or CANCELLED");
        }
        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Trip not found"));
        if (!trip.getOperatorUserId().equals(operatorUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Trip belongs to another operator");
        }

        trip.setStatus(target);
        trip.setEndedAt(Instant.now());
        trip.setOffRouteSince(null);
        tripRepository.save(trip);

        if ("COMPLETED".equals(target) && trip.getBookingId() != null) {
            bookingQueryService.markTripBookingCompleted(trip.getBookingId());
        }

        String code = touristLookupService.findById(trip.getTouristId())
                .map(TouristInternalView::touristCode)
                .orElse(null);
        return toResponse(trip, code);
    }

    public static TripResponse toResponse(Trip trip, String touristCode) {
        List<LatLngDto> waypoints = trip.getAssignedRoute() == null
                ? List.of()
                : Arrays.stream(trip.getAssignedRoute().getCoordinates())
                        .map(c -> new LatLngDto(c.y, c.x))
                        .toList();

        return new TripResponse(
                trip.getId(),
                trip.getTouristId(),
                touristCode,
                trip.getOperatorUserId(),
                trip.getBookingId(),
                trip.getDriverName(),
                trip.getDriverPhone(),
                trip.getVehicleNo(),
                trip.getStatus(),
                trip.getStartedAt(),
                trip.getEndedAt(),
                trip.getLastPingAt(),
                trip.getOffRouteSince(),
                waypoints
        );
    }
}
