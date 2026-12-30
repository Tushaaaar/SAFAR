package com.safar.marketplace;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BookingRepository extends JpaRepository<Booking, UUID> {
    List<Booking> findByTouristIdOrderByCreatedAtDesc(UUID touristId);
    List<Booking> findByOrgIdOrderByCreatedAtDesc(UUID orgId);
    Optional<Booking> findByTripId(UUID tripId);

    Optional<Booking> findFirstByTouristIdAndOrgIdAndStatusOrderByCreatedAtDesc(
            UUID touristId,
            UUID orgId,
            String status
    );

    List<Booking> findByTouristIdAndStatusInOrderByCreatedAtDesc(
            UUID touristId,
            Collection<String> statuses
    );
}
