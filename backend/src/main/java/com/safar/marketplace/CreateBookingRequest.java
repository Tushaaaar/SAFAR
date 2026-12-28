package com.safar.marketplace;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/**
 * SEC-9: Client supplies ONLY listingId and units — zero client price/amount fields accepted.
 */
public record CreateBookingRequest(
        @NotNull UUID listingId,
        @Min(1) @Max(20) Integer units,
        String touristCode
) {
}
