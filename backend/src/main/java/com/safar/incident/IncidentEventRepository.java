package com.safar.incident;

import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Append-only repository for {@link IncidentEvent}.
 * Intentionally omits update and delete methods to preserve immutable audit history.
 */
public interface IncidentEventRepository extends Repository<IncidentEvent, UUID> {

    IncidentEvent save(IncidentEvent event);

    List<IncidentEvent> findByIncidentIdOrderByCreatedAtAsc(UUID incidentId);
}
