package com.safar.trip.repository;

import com.safar.trip.entity.LocationPing;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface LocationPingRepository extends JpaRepository<LocationPing, Long> {
    boolean existsByClientPingId(UUID clientPingId);
}
