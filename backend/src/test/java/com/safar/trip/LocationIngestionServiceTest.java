package com.safar.trip;

import com.safar.touristid.TouristInternalView;
import com.safar.touristid.TouristLookupService;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.PrecisionModel;
import org.mockito.ArgumentCaptor;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LocationIngestionServiceTest {

    private static final GeometryFactory GF = new GeometryFactory(new PrecisionModel(), 4326);

    @Test
    void constructsWgs84PointInLongitudeLatitudeOrderAndDeduplicatesClientPingIds() {
        LocationPingRepository pingRepo = mock(LocationPingRepository.class);
        TripRepository tripRepo = mock(TripRepository.class);
        TouristLookupService lookupService = mock(TouristLookupService.class);
        LocationIngestionService service = new LocationIngestionService(pingRepo, tripRepo, lookupService);

        UUID touristId = UUID.fromString("22222222-2222-2222-2222-222222222201");
        UUID tripId = UUID.fromString("77777777-7777-7777-7777-777777777701");
        UUID dupPingId = UUID.fromString("88888888-8888-8888-8888-888888888801");
        UUID freshPingId = UUID.fromString("88888888-8888-8888-8888-888888888802");

        TouristInternalView consented = new TouristInternalView(
                touristId, "SAFAR-2026-0001", "Emily Watson", "GB", true, "PASSPORT",
                "48cb", null, "+44", "+44", true, "ACTIVE",
                Instant.parse("2027-12-31T23:59:59Z"), "8c53", "ANCHORED", "0x1"
        );
        when(lookupService.findById(touristId)).thenReturn(Optional.of(consented));
        when(pingRepo.existsByClientPingId(dupPingId)).thenReturn(true);
        when(pingRepo.existsByClientPingId(freshPingId)).thenReturn(false);
        when(pingRepo.save(any(LocationPing.class))).thenAnswer(inv -> inv.getArgument(0));

        LineString route = GF.createLineString(new Coordinate[]{
                new Coordinate(91.5859, 26.1061),
                new Coordinate(91.8933, 25.5788)
        });
        Trip trip = new Trip(tripId, touristId, UUID.randomUUID(), null, "Raju", "+91-999", "ML-05-A-1234", route);
        trip.setLastPingAt(Instant.parse("2026-12-27T08:05:00Z"));
        when(tripRepo.findById(tripId)).thenReturn(Optional.of(trip));

        LocationBatchRequest batch = new LocationBatchRequest(
                touristId,
                "SAFAR-2026-0001",
                List.of(
                        new LocationPingItemRequest(dupPingId, tripId, 25.5700, 91.8900, 12.0f, 9.5f, Instant.parse("2026-12-27T08:00:00Z")),
                        new LocationPingItemRequest(freshPingId, tripId, 25.5788, 91.8933, 8.5f, 11.2f, Instant.parse("2026-12-27T08:04:00Z"))
                )
        );

        LocationIngestResponse response = service.ingestBatch(UUID.randomUUID(), batch);

        assertThat(response.received()).isEqualTo(2);
        assertThat(response.accepted()).isEqualTo(1);
        assertThat(response.duplicatesIgnored()).isEqualTo(1);

        ArgumentCaptor<LocationPing> captor = ArgumentCaptor.forClass(LocationPing.class);
        verify(pingRepo, times(1)).save(captor.capture());

        LocationPing saved = captor.getValue();
        assertThat(saved.getPoint().getSRID()).isEqualTo(4326);
        assertThat(saved.getPoint().getX()).isEqualTo(91.8933); // X == longitude
        assertThat(saved.getPoint().getY()).isEqualTo(25.5788); // Y == latitude
        // Earlier out-of-order ping must NOT regress trip.lastPingAt (08:05:00Z -> stays 08:05:00Z)
        assertThat(trip.getLastPingAt()).isEqualTo(Instant.parse("2026-12-27T08:05:00Z"));
    }

    @Test
    void rejectsTrackingBatchWhenConsentIsFalse() {
        LocationPingRepository pingRepo = mock(LocationPingRepository.class);
        TripRepository tripRepo = mock(TripRepository.class);
        TouristLookupService lookupService = mock(TouristLookupService.class);
        LocationIngestionService service = new LocationIngestionService(pingRepo, tripRepo, lookupService);

        UUID touristId = UUID.fromString("22222222-2222-2222-2222-222222222201");
        TouristInternalView unconsented = new TouristInternalView(
                touristId, "SAFAR-2026-0001", "Emily Watson", "GB", true, "PASSPORT",
                "48cb", null, "+44", "+44", false, "ACTIVE",
                Instant.parse("2027-12-31T23:59:59Z"), "8c53", "ANCHORED", "0x1"
        );
        when(lookupService.findById(touristId)).thenReturn(Optional.of(unconsented));

        LocationBatchRequest batch = new LocationBatchRequest(
                touristId,
                null,
                List.of(new LocationPingItemRequest(UUID.randomUUID(), null, 25.5788, 91.8933, 10f, 5f, Instant.now()))
        );

        assertThatThrownBy(() -> service.ingestBatch(UUID.randomUUID(), batch))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Tracking consent is disabled");
    }
}
