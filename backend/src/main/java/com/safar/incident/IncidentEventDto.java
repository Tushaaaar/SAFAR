package com.safar.incident;

import java.time.Instant;
import java.util.UUID;

public record IncidentEventDto(
        Long id,
        UUID incidentId,
        UUID actorUserId,
        String eventType,
        String notes,
        Instant createdAt
) {
}
