package com.safar.operator;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface VerificationLogRepository extends JpaRepository<VerificationLog, UUID> {
}
