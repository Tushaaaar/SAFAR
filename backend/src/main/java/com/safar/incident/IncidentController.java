package com.safar.incident;

import com.safar.auth.AuthPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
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
public class IncidentController {

    private final IncidentService incidentService;

    public IncidentController(IncidentService incidentService) {
        this.incidentService = incidentService;
    }

    @GetMapping
    public ResponseEntity<List<IncidentResponse>> listIncidents(
            @RequestParam(required = false) IncidentStatus status,
            @RequestParam(required = false) IncidentSeverity severity
    ) {
        return ResponseEntity.ok(incidentService.listIncidents(status, severity));
    }

    @GetMapping("/{id}")
    public ResponseEntity<IncidentResponse> getIncident(@PathVariable UUID id) {
        return ResponseEntity.ok(incidentService.getIncident(id));
    }

    @GetMapping("/{id}/events")
    public ResponseEntity<List<IncidentEventResponse>> getIncidentEvents(@PathVariable UUID id) {
        return ResponseEntity.ok(incidentService.getIncidentEvents(id));
    }

    @PostMapping
    public ResponseEntity<IncidentResponse> createIncident(
            @Valid @RequestBody CreateIncidentRequest request,
            Authentication authentication
    ) {
        IncidentResponse created = incidentService.createIncident(request, resolveActor(authentication));
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PostMapping("/{id}/acknowledge")
    public ResponseEntity<IncidentResponse> acknowledgeIncident(
            @PathVariable UUID id,
            @RequestBody(required = false) UpdateIncidentStatusRequest request,
            Authentication authentication
    ) {
        String note = request != null ? request.note() : null;
        return ResponseEntity.ok(incidentService.acknowledgeIncident(id, resolveActor(authentication), note));
    }

    @PostMapping("/{id}/resolve")
    public ResponseEntity<IncidentResponse> resolveIncident(
            @PathVariable UUID id,
            @RequestBody(required = false) UpdateIncidentStatusRequest request,
            Authentication authentication
    ) {
        String note = request != null ? request.note() : null;
        return ResponseEntity.ok(incidentService.resolveIncident(id, resolveActor(authentication), note));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<IncidentResponse> updateStatus(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateIncidentStatusRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(incidentService.updateIncidentStatus(id, request.status(), resolveActor(authentication), request.note()));
    }

    private String resolveActor(Authentication authentication) {
        if (authentication == null) {
            return "system";
        }
        if (authentication.getPrincipal() instanceof AuthPrincipal principal) {
            return principal.username();
        }
        return authentication.getName();
    }
}
