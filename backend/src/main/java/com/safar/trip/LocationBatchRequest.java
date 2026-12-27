package com.safar.trip;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;
import java.util.UUID;

public record LocationBatchRequest(
        UUID touristId,
        String touristCode,
        @NotEmpty(message = "pings list must not be empty")
        List<@Valid LocationPingItemRequest> pings
) {
}
