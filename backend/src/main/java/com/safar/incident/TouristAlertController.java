package com.safar.incident;

import com.safar.auth.AuthPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/tourist")
public class TouristAlertController {

    private final IncidentServiceImpl incidentService;

    public TouristAlertController(IncidentServiceImpl incidentService) {
        this.incidentService = incidentService;
    }

    @PostMapping("/sos")
    @ResponseStatus(HttpStatus.CREATED)
    public IncidentAlertDto triggerSos(@Valid @RequestBody SosTriggerRequest request,
                                       @AuthenticationPrincipal AuthPrincipal principal) {
        UUID userId = principal != null ? principal.userId() : UUID.fromString("00000000-0000-0000-0000-000000000000");
        return incidentService.triggerTouristSos(userId, request);
    }

    @GetMapping("/alerts")
    public List<TouristAlertView> listActiveAlerts(@AuthenticationPrincipal AuthPrincipal principal) {
        UUID userId = principal != null ? principal.userId() : UUID.fromString("00000000-0000-0000-0000-000000000000");
        return incidentService.listActiveAlertsForTourist(userId);
    }

    @PostMapping("/alerts/{incidentId}/ack-pin")
    public TouristPinAckResponse acknowledgeWithPin(@PathVariable("incidentId") UUID incidentId,
                                                    @Valid @RequestBody PinAckRequest request,
                                                    @AuthenticationPrincipal AuthPrincipal principal) {
        UUID userId = principal != null ? principal.userId() : UUID.fromString("00000000-0000-0000-0000-000000000000");
        return incidentService.acknowledgeByTourist(incidentId, userId, request.pin());
    }
}
