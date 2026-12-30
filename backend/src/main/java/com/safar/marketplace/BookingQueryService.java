package com.safar.marketplace;

import java.util.Optional;
import java.util.UUID;

public interface BookingQueryService {
    Optional<BookingSummaryView> findById(UUID bookingId);
    Optional<UUID> findActiveBookingToHold(UUID touristId, UUID tripId);
    void attachTripToBooking(UUID bookingId, UUID tripId, UUID operatorUserId);
    void markTripBookingCompleted(UUID bookingId);

    default Optional<UUID> findOrgIdByOwnerUserId(UUID ownerUserId) {
        return Optional.empty();
    }
}
