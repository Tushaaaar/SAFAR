package com.safar.geofence.repository;

import com.safar.geofence.entity.RiskZone;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface RiskZoneRepository extends JpaRepository<RiskZone, UUID> {}
