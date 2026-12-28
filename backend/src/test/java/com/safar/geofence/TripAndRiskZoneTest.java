package com.safar.geofence;

import com.safar.incident.IncidentTriggerService;
import com.safar.incident.IncidentType;
import com.safar.marketplace.BookingQueryService;
import com.safar.touristid.TouristInternalView;
import com.safar.touristid.TouristLookupService;
import com.safar.trip.CreateTripRequest;
import com.safar.trip.LatLngDto;
import com.safar.trip.Trip;
import com.safar.trip.TripRepository;
import com.safar.trip.TripResponse;
import com.safar.trip.TripService;
import com.safar.trip.UpdateTripStatusRequest;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TripAndRiskZoneTest {

    private static final GeometryFactory GF = new GeometryFactory(new PrecisionModel(), 4326);

    @Test
    void createsAndCompletesTripWiringBookingLifecycleAndSerializesPureLatLngDtos() {
        TripRepository tripRepo = mock(TripRepository.class);
        TouristLookupService lookup = mock(TouristLookupService.class);
        BookingQueryService bookingQuery = mock(BookingQueryService.class);
        TripService tripService = new TripService(tripRepo, lookup, bookingQuery);

        UUID touristId = UUID.fromString("22222222-2222-2222-2222-222222222201");
        UUID bookingId = UUID.fromString("66666666-6666-6666-6666-666666666601");
        UUID cabOperatorId = UUID.fromString("11111111-1111-1111-1111-111111111104");

        when(lookup.findByCode("SAFAR-2026-0001")).thenReturn(Optional.of(new TouristInternalView(
                touristId, "SAFAR-2026-0001", "Emily Watson", "GB", true, "PASSPORT",
                "48cb", null, "+44", "+44", true, "ACTIVE",
                Instant.parse("2027-12-31T23:59:59Z"), "8c53", "ANCHORED", "0x1"
        )));
        when(tripRepo.save(any(Trip.class))).thenAnswer(inv -> inv.getArgument(0));

        TripResponse created = tripService.createTrip(cabOperatorId, new CreateTripRequest(
                "SAFAR-2026-0001",
                bookingId,
                "Banteidor Lyngdoh",
                "+91-9863012345",
                "ML-05-T-4455",
                List.of(new LatLngDto(26.1061, 91.5859), new LatLngDto(25.5788, 91.8933))
        ));

        assertThat(created.status()).isEqualTo("ACTIVE");
        assertThat(created.route()).hasSize(2);
        verify(bookingQuery).attachTripToBooking(eq(bookingId), eq(created.tripId()), eq(cabOperatorId));

        JsonNode json = JsonMapper.builder().build().readTree(JsonMapper.builder().build().writeValueAsString(created));
        assertThat(json.has("assignedRoute")).isFalse();

        // Complete trip -> marks booking COMPLETED
        Trip stored = new Trip(
                created.tripId(), touristId, cabOperatorId, bookingId,
                "Banteidor Lyngdoh", "+91-9863012345", "ML-05-T-4455",
                GF.createLineString(new Coordinate[]{new Coordinate(91.5859, 26.1061), new Coordinate(91.8933, 25.5788)})
        );
        when(tripRepo.findById(created.tripId())).thenReturn(Optional.of(stored));

        TripResponse completed = tripService.updateTripStatus(
                created.tripId(), cabOperatorId, new UpdateTripStatusRequest("COMPLETED")
        );
        assertThat(completed.status()).isEqualTo("COMPLETED");
        verify(bookingQuery).markTripBookingCompleted(bookingId);
    }

    @Test
    void createsClosedPolygonRiskZoneAndRaisesRiskZoneAlertWhenPointEnters() {
        RiskZoneRepository zoneRepo = mock(RiskZoneRepository.class);
        IncidentTriggerService incidentTrigger = mock(IncidentTriggerService.class);
        GeoFenceService geoFenceService = new GeoFenceService(zoneRepo, incidentTrigger);

        when(zoneRepo.save(any(RiskZone.class))).thenAnswer(inv -> inv.getArgument(0));
        RiskZoneDto dto = geoFenceService.createZone(new CreateRiskZoneRequest(
                "Mawkdok Gorge Landslide Zone",
                "HIGH",
                List.of(
                        new LatLngDto(25.4200, 91.7800),
                        new LatLngDto(25.4200, 91.8200),
                        new LatLngDto(25.4550, 91.8200),
                        new LatLngDto(25.4550, 91.7800)
                )
        ));
        assertThat(dto.boundary()).hasSize(5); // auto-closed ring

        RiskZone zoneEntity = new RiskZone(
                dto.id(), dto.name(), dto.severity(),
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
        when(zoneRepo.findByActiveTrueOrderByCreatedAtDesc()).thenReturn(List.of(zoneEntity));
        when(incidentTrigger.raise(any(), any(), any(), anyDouble(), anyDouble(), anyString()))
                .thenReturn(UUID.randomUUID());

        UUID touristId = UUID.randomUUID();
        Point inside = GF.createPoint(new Coordinate(91.8000, 25.4400));
        inside.setSRID(4326);
        geoFenceService.evaluatePoint(touristId, null, inside);

        verify(incidentTrigger).raise(
                eq(IncidentType.RISK_ZONE), eq(touristId), eq(null), eq(25.4400), eq(91.8000), anyString()
        );
    }
}
