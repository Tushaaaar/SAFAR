package com.safar.incident;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record IncidentDetailDto(
        UUID incidentId,
        String type,
        String severity,
        String status,
        UUID touristId,
        String touristCode,
        String touristName,
        String touristPhone,
        String emergencyContact,
        UUID tripId,
        Double lat,
        Double lng,
        String driverPhone,
        int pinAttempts,
        boolean pinLocked,
        String assignedUnit,
        String summaryNote,
        Instant createdAt,
        Instant resolvedAt,
        List<IncidentEventDto> events
) {
}
