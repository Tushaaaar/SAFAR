package com.safar.operator;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VerificationLogRepository extends JpaRepository<VerificationLog, UUID> {
    List<VerificationLog> findTop20ByOperatorUserIdOrderByVerifiedAtDesc(UUID operatorUserId);

    Optional<VerificationLog> findTopByTouristIdAndOperatorUserIdAndActionTypeAndResultValidTrueOrderByVerifiedAtDesc(
            UUID touristId,
            UUID operatorUserId,
            String actionType
    );

    Optional<VerificationLog> findTopByTouristIdAndActionTypeAndResultValidTrueOrderByVerifiedAtDesc(
            UUID touristId,
            String actionType
    );
}
