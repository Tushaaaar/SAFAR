package com.safar.incident;

import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/dev")
@Profile({"dev", "demo"})
public class DevAlertController {

    private final IncidentBroadcaster incidentBroadcaster;

    public DevAlertController(IncidentBroadcaster incidentBroadcaster) {
        this.incidentBroadcaster = incidentBroadcaster;
    }

    @PostMapping("/test-alert")
    public IncidentAlertDto triggerTestAlert(@RequestBody(required = false) Map<String, Object> payload) {
        String type = payload != null && payload.get("type") != null
                ? String.valueOf(payload.get("type"))
                : IncidentType.ROUTE_DEVIATION.name();
        String severity = type.startsWith("SOS") || "SILENT_DISTRESS".equals(type) ? "CRITICAL" : "HIGH";
        double lat = payload != null && payload.get("lat") instanceof Number n ? n.doubleValue() : 25.5788;
        double lng = payload != null && payload.get("lng") instanceof Number n ? n.doubleValue() : 91.8933;
        String note = payload != null && payload.get("note") != null
                ? String.valueOf(payload.get("note"))
                : "Shillong Ward's Lake STOMP smoke test alert";

        IncidentAlertDto dto = new IncidentAlertDto(
                UUID.randomUUID(),
                type,
                severity,
                "OPEN",
                UUID.fromString("22222222-2222-2222-2222-222222222201"),
                "SAFAR-2026-0001",
                "Emily Watson",
                null,
                lat,
                lng,
                "+91-98630-11223",
                note,
                Instant.now()
        );
        incidentBroadcaster.broadcast(dto);
        return dto;
    }
}
