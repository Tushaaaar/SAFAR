package com.safar.incident;

import java.util.Set;
import java.util.UUID;

public interface IncidentTriggerService {
    UUID raise(IncidentType type, UUID touristId, UUID tripId, double lat, double lng, String note);
    Set<IncidentType> findOpenIncidentTypes(UUID touristId);
}
