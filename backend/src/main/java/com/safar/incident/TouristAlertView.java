package com.safar.incident;

import java.time.Instant;
import java.util.UUID;

public record TouristAlertView(
        UUID incidentId,
        String type,
        String severity,
        String status,
        Double lat,
        Double lng,
        String summaryNote,
        boolean pinRequired,
        Instant createdAt
) {
}
