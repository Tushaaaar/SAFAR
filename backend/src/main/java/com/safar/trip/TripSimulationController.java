package com.safar.trip;

import com.safar.auth.AuthPrincipal;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@Profile({"dev", "demo"})
@RequestMapping("/api/operator/trips")
public class TripSimulationController {

    private final TripSimulationService tripSimulationService;

    public TripSimulationController(TripSimulationService tripSimulationService) {
        this.tripSimulationService = tripSimulationService;
    }

    @PostMapping("/{tripId}/simulate-drive")
    public SimulateDriveResponse simulateDrive(@PathVariable("tripId") UUID tripId,
                                               @AuthenticationPrincipal AuthPrincipal principal) {
        UUID operatorId = principal != null ? principal.userId() : null;
        return tripSimulationService.simulateDrive(tripId, operatorId);
    }
}
