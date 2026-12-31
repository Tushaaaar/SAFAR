package com.safar.marketplace;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface BookingQueryService {
    Optional<BookingSummaryView> findById(UUID bookingId);
    Optional<UUID> findActiveBookingToHold(UUID touristId, UUID tripId);
    void attachTripToBooking(UUID bookingId, UUID tripId, UUID operatorUserId);
    void markTripBookingCompleted(UUID bookingId);

    default Map<UUID, BookingSummaryView> findByIds(Set<UUID> bookingIds) {
        if (bookingIds == null || bookingIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, BookingSummaryView> out = new LinkedHashMap<>();
        for (UUID id : bookingIds) {
            findById(id).ifPresent(v -> out.put(id, v));
        }
        return out;
    }

    default Optional<UUID> findOrgIdByOwnerUserId(UUID ownerUserId) {
        return Optional.empty();
    }

    default Optional<OperatorOrgSummaryView> findOrgSummaryByOwnerUserId(UUID ownerUserId) {
        return Optional.empty();
    }

    default void markBookingConfirmedIfPending(UUID bookingId) {
    }
}
