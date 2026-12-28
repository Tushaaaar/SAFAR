package com.safar.trip;

import com.safar.auth.AuthPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/operator/trips")
public class OperatorTripController {

    private static final UUID ANONYMOUS_OPERATOR_ID = UUID.fromString("00000000-0000-0000-0000-000000000000");

    private final TripService tripService;

    public OperatorTripController(TripService tripService) {
        this.tripService = tripService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TripResponse createTrip(@Valid @RequestBody CreateTripRequest request,
                                   @AuthenticationPrincipal AuthPrincipal principal) {
        UUID operatorId = principal != null ? principal.userId() : ANONYMOUS_OPERATOR_ID;
        return tripService.createTrip(operatorId, request);
    }

    @GetMapping
    public List<TripResponse> listTrips(@RequestParam(value = "status", required = false) String status,
                                        @AuthenticationPrincipal AuthPrincipal principal) {
        UUID operatorId = principal != null ? principal.userId() : ANONYMOUS_OPERATOR_ID;
        return tripService.listOperatorTrips(operatorId, status);
    }

    @PatchMapping("/{tripId}")
    public TripResponse updateStatus(@PathVariable("tripId") UUID tripId,
                                     @Valid @RequestBody UpdateTripStatusRequest request,
                                     @AuthenticationPrincipal AuthPrincipal principal) {
        UUID operatorId = principal != null ? principal.userId() : ANONYMOUS_OPERATOR_ID;
        return tripService.updateTripStatus(tripId, operatorId, request);
    }
}
