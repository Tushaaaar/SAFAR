package com.safar.marketplace;

import java.time.Instant;
import java.util.UUID;

public record ListingResponse(
        UUID id,
        UUID orgId,
        String orgName,
        String city,
        boolean verifiedBadge,
        String title,
        String category,
        String description,
        long pricePaise,
        String defaultRouteJson,
        Double lat,
        Double lng,
        boolean active,
        Instant createdAt
) {
}
