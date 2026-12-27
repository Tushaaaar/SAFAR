package com.safar.operator;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface VerificationLogRepository extends JpaRepository<VerificationLog, UUID> {
    List<VerificationLog> findTop20ByOperatorUserIdOrderByVerifiedAtDesc(UUID operatorUserId);
}
