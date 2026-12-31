package com.safar.trip;

import com.safar.touristid.TouristInternalView;
import com.safar.touristid.TouristLookupService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/safety/trips")
public class SafetyTripTelemetryController {

    public record ActiveTripMapDto(
            TripResponse trip,
            TripTelemetrySnapshot telemetry
    ) {
    }

    private final TripRepository tripRepository;
    private final TripQueryService tripQueryService;
    private final TouristLookupService touristLookupService;

    public SafetyTripTelemetryController(TripRepository tripRepository,
                                         TripQueryService tripQueryService,
                                         TouristLookupService touristLookupService) {
        this.tripRepository = tripRepository;
        this.tripQueryService = tripQueryService;
        this.touristLookupService = touristLookupService;
    }

    @GetMapping("/active")
    public List<ActiveTripMapDto> listActiveTripsForMap() {
        List<Trip> activeTrips = tripRepository.findByStatusOrderByStartedAtDesc("ACTIVE");
        if (activeTrips.isEmpty()) {
            return List.of();
        }

        Set<UUID> touristIds = activeTrips.stream().map(Trip::getTouristId).collect(Collectors.toSet());
        Set<UUID> tripIds = activeTrips.stream().map(Trip::getId).collect(Collectors.toSet());

        Map<UUID, TouristInternalView> touristsById = touristLookupService.findByIds(touristIds);
        Map<UUID, TripTelemetrySnapshot> snapshotsByTripId = tripQueryService.getTelemetrySnapshots(tripIds);

        return activeTrips.stream()
                .map(t -> {
                    TouristInternalView tv = touristsById.get(t.getTouristId());
                    String code = tv != null ? tv.touristCode() : null;
                    TripResponse tripResp = TripService.toResponse(t, code);
                    return new ActiveTripMapDto(tripResp, snapshotsByTripId.get(t.getId()));
                })
                .toList();
    }
}
