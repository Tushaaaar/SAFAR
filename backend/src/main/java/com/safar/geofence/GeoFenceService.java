package com.safar.geofence;

import com.safar.incident.IncidentTriggerService;
import com.safar.incident.IncidentType;
import com.safar.trip.LatLngDto;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.Polygon;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class GeoFenceService {

    private static final GeometryFactory GEOMETRY_FACTORY = new GeometryFactory(new PrecisionModel(), 4326);
    private static final Set<String> SEVERITIES = Set.of("LOW", "MEDIUM", "HIGH");

    private final RiskZoneRepository riskZoneRepository;
    private final IncidentTriggerService incidentTriggerService;

    public GeoFenceService(RiskZoneRepository riskZoneRepository,
                           IncidentTriggerService incidentTriggerService) {
        this.riskZoneRepository = riskZoneRepository;
        this.incidentTriggerService = incidentTriggerService;
    }

    @Transactional(readOnly = true)
    public List<RiskZoneDto> listActiveZones() {
        return riskZoneRepository.findByActiveTrueOrderByCreatedAtDesc()
                .stream()
                .map(GeoFenceService::toDto)
                .toList();
    }

    @Transactional
    public RiskZoneDto createZone(CreateRiskZoneRequest request) {
        String severity = request.severity().trim().toUpperCase(Locale.ROOT);
        if (!SEVERITIES.contains(severity)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Risk zone severity must be LOW, MEDIUM, or HIGH");
        }
        if (request.boundary() == null || request.boundary().size() < 3) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Polygon boundary requires at least 3 vertices");
        }

        List<Coordinate> ring = new ArrayList<>(request.boundary().size() + 1);
        for (LatLngDto pt : request.boundary()) {
            ring.add(new Coordinate(pt.lng(), pt.lat()));
        }
        Coordinate first = ring.getFirst();
        Coordinate last = ring.getLast();
        if (!first.equals2D(last)) {
            ring.add(new Coordinate(first.x, first.y));
        }

        Polygon polygon = GEOMETRY_FACTORY.createPolygon(ring.toArray(Coordinate[]::new));
        polygon.setSRID(4326);
        if (!polygon.isValid()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid self-intersecting risk-zone polygon");
        }

        RiskZone zone = new RiskZone(UUID.randomUUID(), request.name().trim(), severity, polygon, true);
        riskZoneRepository.save(zone);
        return toDto(zone);
    }

    public void evaluatePoint(UUID touristId, UUID tripId, Point point) {
        if (touristId == null || point == null) {
            return;
        }
        double lng = point.getX();
        double lat = point.getY();

        List<RiskZone> matched = riskZoneRepository.findContainingActiveZones(lng, lat);
        if (matched.isEmpty()) {
            matched = riskZoneRepository.findByActiveTrueOrderByCreatedAtDesc()
                    .stream()
                    .filter(z -> z.getBoundary() != null && z.getBoundary().covers(point))
                    .toList();
        }
        for (RiskZone zone : matched) {
            incidentTriggerService.raise(
                    IncidentType.RISK_ZONE,
                    touristId,
                    tripId,
                    lat,
                    lng,
                    "Entered " + zone.getSeverity() + " risk zone: " + zone.getName()
            );
        }
    }

    private static RiskZoneDto toDto(RiskZone zone) {
        List<LatLngDto> coords = zone.getBoundary() == null
                ? List.of()
                : Arrays.stream(zone.getBoundary().getExteriorRing().getCoordinates())
                        .map(c -> new LatLngDto(c.y, c.x))
                        .toList();
        return new RiskZoneDto(
                zone.getId(),
                zone.getName(),
                zone.getSeverity(),
                zone.isActive(),
                coords,
                zone.getCreatedAt()
        );
    }
}
