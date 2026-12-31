package com.safar.trip;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface LocationPingRepository extends JpaRepository<LocationPing, Long> {
    boolean existsByClientPingId(UUID clientPingId);
    Optional<LocationPing> findTopByTripIdOrderByRecordedAtDesc(UUID tripId);
    List<LocationPing> findByTripIdInOrderByRecordedAtDesc(Set<UUID> tripIds);
    int countByTripId(UUID tripId);
}
