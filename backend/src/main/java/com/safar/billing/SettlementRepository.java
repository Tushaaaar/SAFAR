package com.safar.billing;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SettlementRepository extends JpaRepository<Settlement, UUID> {
    Optional<Settlement> findByBookingId(UUID bookingId);
    List<Settlement> findByOrgIdOrderByUpdatedAtDesc(UUID orgId);
    List<Settlement> findAllByOrderByUpdatedAtDesc();
}
