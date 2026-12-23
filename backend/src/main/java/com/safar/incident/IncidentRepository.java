package com.safar.incident;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface IncidentRepository extends JpaRepository<Incident, UUID> {

    List<Incident> findAllByOrderByCreatedAtDesc();

    List<Incident> findByStatusOrderByCreatedAtDesc(IncidentStatus status);

    List<Incident> findBySeverityOrderByCreatedAtDesc(IncidentSeverity severity);

    List<Incident> findByStatusAndSeverityOrderByCreatedAtDesc(IncidentStatus status, IncidentSeverity severity);

    boolean existsByIncidentTypeAndTitleAndLatitudeAndLongitudeAndStatus(
            String incidentType,
            String title,
            double latitude,
            double longitude,
            IncidentStatus status
    );
}
