package com.safar.anomaly;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AnomalyScoreRepository extends JpaRepository<AnomalyScore, Long> {
    List<AnomalyScore> findTop10ByTouristIdOrderByComputedAtDesc(UUID touristId);
}
