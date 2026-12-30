package com.safar.trip;

import com.safar.touristid.TouristInternalView;
import com.safar.touristid.TouristLookupService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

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
        return tripRepository.findByStatusOrderByStartedAtDesc("ACTIVE")
                .stream()
                .map(t -> {
                    String code = touristLookupService.findById(t.getTouristId())
                            .map(TouristInternalView::touristCode)
                            .orElse(null);
                    TripResponse tripResp = TripService.toResponse(t, code);
                    TripTelemetrySnapshot snap = tripQueryService.getTelemetrySnapshot(t.getId()).orElse(null);
                    return new ActiveTripMapDto(tripResp, snap);
                })
                .toList();
    }
}
