package com.safar.incident;

import java.time.Instant;
import java.util.UUID;

/**
 * Pure Java record DTO for STOMP & REST incident alerts (never exposes raw JTS Geometry).
 */
public record IncidentAlertDto(
        UUID incidentId,
        String type,
        String severity,
        String status,
        UUID touristId,
        String touristCode,
        String touristName,
        UUID tripId,
        Double lat,
        Double lng,
        String driverPhone,
        String summaryNote,
        Instant createdAt
) {
    public static IncidentAlertDto fromEntity(Incident incident, String touristCode, String touristName) {
        Double lat = incident.getLastPoint() != null ? incident.getLastPoint().getY() : null;
        Double lng = incident.getLastPoint() != null ? incident.getLastPoint().getX() : null;
        return new IncidentAlertDto(
                incident.getId(),
                incident.getType().name(),
                incident.getSeverity(),
                incident.getStatus(),
                incident.getTouristId(),
                touristCode,
                touristName,
                incident.getTripId(),
                lat,
                lng,
                incident.getDriverPhone(),
                incident.getSummaryNote(),
                incident.getCreatedAt()
        );
    }
}
