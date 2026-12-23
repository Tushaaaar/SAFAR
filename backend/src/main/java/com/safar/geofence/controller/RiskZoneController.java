package com.safar.geofence.controller;

import com.safar.geofence.service.GeoFenceService;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/risk-zones")
public class RiskZoneController {
    private final GeoFenceService service;
    public RiskZoneController(GeoFenceService service) { this.service = service; }
    @GetMapping("/count")
    public Map<String, Long> count() { return Map.of("count", service.riskZoneCount()); }
}
