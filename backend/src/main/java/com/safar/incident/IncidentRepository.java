package com.safar.incident;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IncidentRepository extends JpaRepository<Incident, UUID> {
    List<Incident> findByStatusInOrderByCreatedAtDesc(Collection<String> statuses);
    List<Incident> findByTouristIdAndStatusIn(UUID touristId, Collection<String> statuses);
    Optional<Incident> findFirstByTouristIdAndTypeAndStatusIn(UUID touristId, IncidentType type, Collection<String> statuses);
}
