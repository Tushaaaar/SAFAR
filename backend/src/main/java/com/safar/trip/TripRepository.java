package com.safar.trip;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TripRepository extends JpaRepository<Trip, UUID> {
    List<Trip> findByStatusOrderByStartedAtDesc(String status);
    List<Trip> findByTouristIdAndStatusOrderByStartedAtDesc(UUID touristId, String status);
    List<Trip> findByOperatorUserIdOrderByStartedAtDesc(UUID operatorUserId);

    @Query(
            value = """
                    SELECT ST_Distance(
                        t.assigned_route::geography,
                        ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography
                    )
                    FROM trips t
                    WHERE t.id = :tripId
                    """,
            nativeQuery = true
    )
    Optional<Double> computeOffRouteMeters(@Param("tripId") UUID tripId,
                                           @Param("lng") double lng,
                                           @Param("lat") double lat);
}
