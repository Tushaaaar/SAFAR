package com.safar.touristid;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface TouristProfileRepository extends JpaRepository<TouristProfile, UUID> {
    Optional<TouristProfile> findByTouristCode(String touristCode);
    Optional<TouristProfile> findByUserId(UUID userId);
}
