package com.safar.trip.repository;

import com.safar.trip.entity.Trip;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TripRepository extends JpaRepository<Trip, UUID> {
    @Modifying
    @Query(
        value = "UPDATE trips SET last_ping_at = GREATEST(COALESCE(last_ping_at, :recordedAt), :recordedAt) WHERE id = :tripId",
        nativeQuery = true
    )
    int updateLastPingAtIfGreater(@Param("tripId") UUID tripId, @Param("recordedAt") Instant recordedAt);
}
