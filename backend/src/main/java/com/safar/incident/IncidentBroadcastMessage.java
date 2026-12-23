package com.safar.incident;

import java.time.Instant;
import java.util.UUID;

/**
 * Consistent STOMP payload broadcast on {@code /topic/incidents} and {@code /topic/alerts}.
 * Intentionally excludes sensitive tourist PII.
 */
public record IncidentBroadcastMessage(
        UUID incidentId,
        String eventType,
        String incidentType,
        String title,
        IncidentSeverity severity,
        IncidentStatus status,
        String location,
        double latitude,
        double longitude,
        Instant timestamp
) {
    public static IncidentBroadcastMessage from(Incident incident, String eventType, Instant timestamp) {
        return new IncidentBroadcastMessage(
                incident.getId(),
                eventType,
                incident.getIncidentType(),
                incident.getTitle(),
                incident.getSeverity(),
                incident.getStatus(),
                incident.getLocation(),
                incident.getLatitude(),
                incident.getLongitude(),
                timestamp != null ? timestamp : Instant.now()
        );
    }
}
