package com.safar.marketplace;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface OperatorOrgRepository extends JpaRepository<OperatorOrg, UUID> {
    Optional<OperatorOrg> findByOwnerUserId(UUID ownerUserId);
}
