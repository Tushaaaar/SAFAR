package com.safar.incident;

import java.time.Instant;
import java.util.UUID;

public record IncidentResponse(
        UUID id,
        String incidentType,
        String title,
        String description,
        double latitude,
        double longitude,
        IncidentSeverity severity,
        IncidentStatus status,
        String location,
        String reportedBy,
        Instant createdAt,
        Instant updatedAt,
        Instant resolvedAt
) {
    public static IncidentResponse from(Incident incident) {
        return new IncidentResponse(
                incident.getId(),
                incident.getIncidentType(),
                incident.getTitle(),
                incident.getDescription(),
                incident.getLatitude(),
                incident.getLongitude(),
                incident.getSeverity(),
                incident.getStatus(),
                incident.getLocation(),
                incident.getReportedBy(),
                incident.getCreatedAt(),
                incident.getUpdatedAt(),
                incident.getResolvedAt()
        );
    }
}
