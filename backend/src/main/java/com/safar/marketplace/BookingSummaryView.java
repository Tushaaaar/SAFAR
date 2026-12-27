package com.safar.marketplace;

import java.util.UUID;

public record BookingSummaryView(
        UUID id,
        String bookingCode,
        UUID touristId,
        UUID orgId,
        UUID listingId,
        String category,
        UUID tripId,
        long grossPaise,
        String status
) {
}
