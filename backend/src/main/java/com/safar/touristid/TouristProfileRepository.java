package com.safar.touristid;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TouristProfileRepository extends JpaRepository<TouristProfile, UUID> {
    Optional<TouristProfile> findByTouristCode(String touristCode);
    Optional<TouristProfile> findByUserId(UUID userId);
    Optional<TouristProfile> findByDocBlindIndexAndStatus(String docBlindIndex, String status);
    List<TouristProfile> findByChainSyncStatusOrderByCreatedAtAsc(String chainSyncStatus);
    List<TouristProfile> findTop20ByOrderByCreatedAtDesc();
    long countByStatus(String status);
    long countByChainSyncStatus(String chainSyncStatus);

    @Query("""
            SELECT p FROM TouristProfile p
            WHERE LOWER(p.touristCode) LIKE LOWER(CONCAT('%', :q, '%'))
               OR LOWER(p.fullName) LIKE LOWER(CONCAT('%', :q, '%'))
            ORDER BY p.createdAt DESC
            """)
    List<TouristProfile> searchForBooth(@Param("q") String q);
}
