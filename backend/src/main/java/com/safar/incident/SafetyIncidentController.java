package com.safar.incident;

import com.safar.auth.AuthPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/safety/incidents")
public class SafetyIncidentController {

    private final IncidentServiceImpl incidentService;

    public SafetyIncidentController(IncidentServiceImpl incidentService) {
        this.incidentService = incidentService;
    }

    @GetMapping
    public List<IncidentAlertDto> listIncidents(
            @RequestParam(value = "status", required = false) String statusCsv
    ) {
        return incidentService.listIncidentsForSafety(statusCsv);
    }

    @GetMapping("/{incidentId}")
    public IncidentDetailDto getDetail(@PathVariable("incidentId") UUID incidentId) {
        return incidentService.getIncidentDetail(incidentId);
    }

    @GetMapping("/{incidentId}/events")
    public List<IncidentEventDto> listEvents(@PathVariable("incidentId") UUID incidentId) {
        return incidentService.getIncidentDetail(incidentId).events();
    }

    @PostMapping("/{incidentId}/verify-pin")
    public OfficerPinVerifyResponse verifyPin(@PathVariable("incidentId") UUID incidentId,
                                              @Valid @RequestBody PinAckRequest request,
                                              @AuthenticationPrincipal AuthPrincipal principal) {
        UUID officerId = principal != null ? principal.userId() : null;
        return incidentService.verifyPinByOfficer(incidentId, officerId, request.pin());
    }

    @PatchMapping("/{incidentId}")
    public IncidentDetailDto updateIncident(@PathVariable("incidentId") UUID incidentId,
                                            @Valid @RequestBody UpdateIncidentRequest request,
                                            @AuthenticationPrincipal AuthPrincipal principal) {
        UUID officerId = principal != null ? principal.userId() : null;
        return incidentService.updateIncident(incidentId, officerId, request);
    }
}
