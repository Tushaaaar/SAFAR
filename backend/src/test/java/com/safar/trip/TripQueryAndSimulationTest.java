package com.safar.trip;

import com.safar.geofence.GeoFenceService;
import com.safar.geofence.RiskZone;
import com.safar.geofence.RiskZoneRepository;
import com.safar.incident.IncidentTriggerService;
import com.safar.incident.IncidentType;
import com.safar.touristid.TouristInternalView;
import com.safar.touristid.TouristLookupService;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.PrecisionModel;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TripQueryAndSimulationTest {

    private static final GeometryFactory GF = new GeometryFactory(new PrecisionModel(), 4326);

    @Test
    void detectsSilentActiveTripsAndDrivesDeviationPlusRiskZoneAlertsViaSimulateDrive() {
        TripRepository tripRepo = mock(TripRepository.class);
        LocationPingRepository pingRepo = mock(LocationPingRepository.class);
        RiskZoneRepository zoneRepo = mock(RiskZoneRepository.class);
        TouristLookupService lookup = mock(TouristLookupService.class);
        IncidentTriggerService incidentTrigger = mock(IncidentTriggerService.class);

        UUID touristId = UUID.fromString("22222222-2222-2222-2222-222222222201");
        UUID cabOperatorId = UUID.fromString("11111111-1111-1111-1111-111111111104");
        UUID tripId = UUID.fromString("77777777-7777-7777-7777-777777777701");

        LineString route = GF.createLineString(new Coordinate[]{
                new Coordinate(91.8933, 25.5700),
                new Coordinate(91.8933, 25.6000)
        });
        Trip activeTrip = new Trip(tripId, touristId, cabOperatorId, null, "Raju", "+91-9863000001", "ML-05-C-9999", route);
        activeTrip.setLastPingAt(Instant.now().minusSeconds(300));

        List<LocationPing> savedPings = new ArrayList<>();
        when(tripRepo.findByStatusOrderByStartedAtDesc("ACTIVE")).thenReturn(List.of(activeTrip));
        when(tripRepo.findById(tripId)).thenReturn(Optional.of(activeTrip));
        when(tripRepo.save(any(Trip.class))).thenAnswer(inv -> inv.getArgument(0));
        when(tripRepo.computeOffRouteMeters(any(), anyDouble(), anyDouble())).thenReturn(Optional.empty());

        when(pingRepo.existsByClientPingId(any())).thenReturn(false);
        when(pingRepo.save(any(LocationPing.class))).thenAnswer(inv -> {
            LocationPing p = inv.getArgument(0);
            savedPings.add(p);
            return p;
        });
        when(pingRepo.findTopByTripIdOrderByRecordedAtDesc(tripId))
                .thenAnswer(inv -> savedPings.isEmpty() ? Optional.empty() : Optional.of(savedPings.getLast()));
        when(pingRepo.countByTripId(tripId)).thenAnswer(inv -> savedPings.size());

        RiskZone mawkdok = new RiskZone(
                UUID.fromString("55555555-5555-5555-5555-555555555501"),
                "Mawkdok Gorge Landslide Zone",
                "HIGH",
                GF.createPolygon(new Coordinate[]{
                        new Coordinate(91.7800, 25.4200),
                        new Coordinate(91.8200, 25.4200),
                        new Coordinate(91.8200, 25.4550),
                        new Coordinate(91.7800, 25.4550),
                        new Coordinate(91.7800, 25.4200)
                }),
                true
        );
        when(zoneRepo.findContainingActiveZones(anyDouble(), anyDouble())).thenReturn(List.of());
        when(zoneRepo.findByActiveTrueOrderByCreatedAtDesc()).thenReturn(List.of(mawkdok));

        when(lookup.findById(touristId)).thenReturn(Optional.of(new TouristInternalView(
                touristId, "SAFAR-2026-0001", "Emily Watson", "GB", true, "PASSPORT",
                "48cb", null, "+44", "+44", true, "ACTIVE",
                Instant.parse("2027-12-31T23:59:59Z"), "8c53", "ANCHORED", "0x1"
        )));
        when(incidentTrigger.raise(any(), any(), any(), anyDouble(), anyDouble(), anyString()))
                .thenReturn(UUID.randomUUID());

        TripQueryServiceImpl tripQueryService = new TripQueryServiceImpl(tripRepo, pingRepo);
        List<SilentTripView> silent = tripQueryService.findSilentActiveTrips(Duration.ofSeconds(180));
        assertThat(silent).hasSize(1);
        assertThat(silent.getFirst().driverPhone()).isEqualTo("+91-9863000001");

        DeviationTracker deviationTracker = new DeviationTracker(tripRepo, incidentTrigger, 500.0, 15L);
        GeoFenceService geoFenceService = new GeoFenceService(zoneRepo, incidentTrigger);
        LocationIngestionService ingestionService = new LocationIngestionService(
                pingRepo, tripRepo, lookup, deviationTracker, geoFenceService
        );
        TripSimulationService simService = new TripSimulationService(tripRepo, ingestionService, 15L);

        SimulateDriveResponse simRes = simService.simulateDrive(tripId, cabOperatorId);
        assertThat(simRes.pingsIngested()).isGreaterThanOrEqualTo(4);

        verify(incidentTrigger, atLeastOnce()).raise(
                eq(IncidentType.ROUTE_DEVIATION), eq(touristId), eq(tripId), anyDouble(), anyDouble(), anyString()
        );
        verify(incidentTrigger, atLeastOnce()).raise(
                eq(IncidentType.RISK_ZONE), eq(touristId), eq(tripId), anyDouble(), anyDouble(), anyString()
        );

        Optional<TripTelemetrySnapshot> snap = tripQueryService.getTelemetrySnapshot(tripId);
        assertThat(snap).isPresent();
        assertThat(snap.get().totalPings()).isEqualTo(simRes.pingsIngested());
    }
}
