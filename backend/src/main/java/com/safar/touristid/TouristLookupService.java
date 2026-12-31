package com.safar.touristid;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface TouristLookupService {
    Optional<TouristInternalView> findByCode(String touristCode);
    Optional<TouristInternalView> findById(UUID touristId);
    PinResult evaluatePin(UUID touristId, String rawPin);

    default Map<UUID, TouristInternalView> findByIds(Set<UUID> touristIds) {
        if (touristIds == null || touristIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, TouristInternalView> out = new LinkedHashMap<>();
        for (UUID id : touristIds) {
            findById(id).ifPresent(view -> out.put(id, view));
        }
        return out;
    }

    default Map<String, Long> countSummaryStats() {
        return Map.of();
    }
}
