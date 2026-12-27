package com.safar.trip;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface TripRepository extends JpaRepository<Trip, UUID> {
    List<Trip> findByStatusOrderByStartedAtDesc(String status);
    List<Trip> findByTouristIdAndStatusOrderByStartedAtDesc(UUID touristId, String status);
}
