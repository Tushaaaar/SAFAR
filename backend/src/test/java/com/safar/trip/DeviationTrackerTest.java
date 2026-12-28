package com.safar.trip;

import com.safar.incident.IncidentTriggerService;
import com.safar.incident.IncidentType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DeviationTrackerTest {

    private static final GeometryFactory GF = new GeometryFactory(new PrecisionModel(), 4326);
    private static final UUID TOURIST_ID = UUID.fromString("22222222-2222-2222-2222-222222222201");
    private static final UUID TRIP_ID = UUID.fromString("77777777-7777-7777-7777-777777777701");

    private TripRepository tripRepository;
    private IncidentTriggerService incidentTriggerService;
    private DeviationTracker deviationTracker;
    private Trip activeTrip;

    @BeforeEach
    void setUp() {
        tripRepository = mock(TripRepository.class);
        incidentTriggerService = mock(IncidentTriggerService.class);
        // 500m threshold, 15s sustained window (demo profile equivalent)
        deviationTracker = new DeviationTracker(tripRepository, incidentTriggerService, 500.0, 15L);

        // Straight N-S corridor along longitude 91.8933 from lat 25.5700 to 25.6000
        LineString route = GF.createLineString(new Coordinate[]{
                new Coordinate(91.8933, 25.5700),
                new Coordinate(91.8933, 25.6000)
        });
        activeTrip = new Trip(TRIP_ID, TOURIST_ID, UUID.randomUUID(), null, "Raju", "+91-999", "ML-05-A-1234", route);
        when(tripRepository.computeOffRouteMeters(any(UUID.class), anyDouble(), anyDouble())).thenReturn(Optional.empty());
        when(tripRepository.save(any(Trip.class))).thenAnswer(inv -> inv.getArgument(0));
        when(incidentTriggerService.raise(any(), any(), any(), anyDouble(), anyDouble(), anyString()))
                .thenReturn(UUID.randomUUID());
    }

    @Test
    void ignoresNoisyAccuracySpikeAndSingleOffRoutePingButTriggersOnSustainedDeviation() {
        Instant t0 = Instant.parse("2026-12-28T10:00:00Z");

        // 1) Noisy accuracy_m = 150 (> 100m) 800m east -> MUST BE IGNORED (0 alerts, offRouteSince stays null)
        LocationPing noisyPing = ping(25.5800, 91.9015, 150.0f, t0);
        deviationTracker.evaluatePing(activeTrip, noisyPing);
        assertThat(activeTrip.getOffRouteSince()).isNull();
        verify(incidentTriggerService, never()).raise(any(), any(), any(), anyDouble(), anyDouble(), anyString());

        // 2) Single valid off-route spike (~750m east at lng 91.9008) -> starts timer, 0 alerts yet (P10)
        LocationPing spike1 = ping(25.5800, 91.9008, 12.0f, t0.plusSeconds(10));
        deviationTracker.evaluatePing(activeTrip, spike1);
        assertThat(activeTrip.getOffRouteSince()).isEqualTo(t0.plusSeconds(10));
        verify(incidentTriggerService, never()).raise(any(), any(), any(), anyDouble(), anyDouble(), anyString());

        // 3) Back on route at t0+18s -> resets offRouteSince to null!
        LocationPing backOnRoute = ping(25.5820, 91.8934, 10.0f, t0.plusSeconds(18));
        deviationTracker.evaluatePing(activeTrip, backOnRoute);
        assertThat(activeTrip.getOffRouteSince()).isNull();

        // 4) Sustained ~650m off-route from t0+30s to t0+46s (16s >= 15s threshold) -> raises 1 ROUTE_DEVIATION!
        LocationPing offStart = ping(25.5850, 91.8998, 9.0f, t0.plusSeconds(30));
        LocationPing offSustained = ping(25.5860, 91.8998, 9.0f, t0.plusSeconds(46));
        deviationTracker.evaluatePing(activeTrip, offStart);
        verify(incidentTriggerService, never()).raise(any(), any(), any(), anyDouble(), anyDouble(), anyString());

        deviationTracker.evaluatePing(activeTrip, offSustained);
        verify(incidentTriggerService, times(1)).raise(
                eq(IncidentType.ROUTE_DEVIATION),
                eq(TOURIST_ID),
                eq(TRIP_ID),
                eq(25.5860),
                eq(91.8998),
                anyString()
        );
    }

    private static LocationPing ping(double lat, double lng, float accuracyM, Instant recordedAt) {
        Point pt = GF.createPoint(new Coordinate(lng, lat));
        pt.setSRID(4326);
        return new LocationPing(UUID.randomUUID(), TRIP_ID, TOURIST_ID, pt, accuracyM, 12.0f, recordedAt);
    }
}
