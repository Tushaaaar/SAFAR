package com.safar.geofence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface RiskZoneRepository extends JpaRepository<RiskZone, UUID> {
    List<RiskZone> findByActiveTrueOrderByCreatedAtDesc();

    @Query(
            value = """
                    SELECT * FROM risk_zones rz
                    WHERE rz.active = TRUE
                      AND ST_Contains(rz.boundary, ST_SetSRID(ST_MakePoint(:lng, :lat), 4326))
                    """,
            nativeQuery = true
    )
    List<RiskZone> findContainingActiveZones(@Param("lng") double lng, @Param("lat") double lat);
}
