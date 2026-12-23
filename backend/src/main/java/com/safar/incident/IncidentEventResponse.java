package com.safar.incident;

import java.time.Instant;
import java.util.UUID;

public record IncidentEventResponse(
        UUID id,
        UUID incidentId,
        String eventType,
        String eventDescription,
        String actor,
        Instant createdAt
) {
    public static IncidentEventResponse from(IncidentEvent event) {
        return new IncidentEventResponse(
                event.getId(),
                event.getIncidentId(),
                event.getEventType(),
                event.getEventDescription(),
                event.getActor(),
                event.getCreatedAt()
        );
    }
}
