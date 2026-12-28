package com.safar.marketplace;

import java.time.Instant;
import java.util.UUID;

public record BookingViewResponse(
        UUID id,
        String bookingCode,
        UUID touristId,
        UUID orgId,
        String orgName,
        UUID listingId,
        String listingTitle,
        String category,
        UUID tripId,
        int units,
        long grossPaise,
        int commissionBps,
        long commissionPaise,
        long gstPaise,
        long tcsPaise,
        long operatorNetPaise,
        String status,
        Instant createdAt
) {
}
