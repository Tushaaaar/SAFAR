package com.safar.geofence.service;

import com.safar.geofence.repository.RiskZoneRepository;
import org.springframework.stereotype.Service;

@Service
public class GeoFenceService {
    private final RiskZoneRepository repository;
    public GeoFenceService(RiskZoneRepository repository) { this.repository = repository; }
    public long riskZoneCount() { return repository.count(); }
}
