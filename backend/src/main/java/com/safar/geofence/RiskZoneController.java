package com.safar.geofence;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/safety/risk-zones")
public class RiskZoneController {

    private final GeoFenceService geoFenceService;

    public RiskZoneController(GeoFenceService geoFenceService) {
        this.geoFenceService = geoFenceService;
    }

    @GetMapping
    public List<RiskZoneDto> listRiskZones() {
        return geoFenceService.listActiveZones();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RiskZoneDto createRiskZone(@Valid @RequestBody CreateRiskZoneRequest request) {
        return geoFenceService.createZone(request);
    }
}
