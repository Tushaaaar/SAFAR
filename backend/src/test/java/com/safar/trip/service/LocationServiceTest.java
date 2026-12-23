package com.safar.trip.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.safar.trip.dto.LocationBatchRequest;
import com.safar.trip.dto.LocationPingRequest;
import com.safar.trip.entity.LocationPing;
import com.safar.trip.repository.LocationPingRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(MockitoExtension.class)
class LocationServiceTest {

    @Mock
    private LocationPingRepository repository;

    @InjectMocks
    private LocationService service;

    @Test
    void ingestSinglePingWithNullTripIdAndVerifyJtsCoordinatesAndSrid() {
        UUID pingId = UUID.randomUUID();
        Instant ts = Instant.parse("2026-12-23T10:00:00Z");
        LocationPingRequest req = new LocationPingRequest(pingId, null, 25.5788, 91.8933, 10.5, 5.2, ts);

        when(repository.existsByClientPingId(pingId)).thenReturn(false);
        when(repository.save(any(LocationPing.class))).thenAnswer(inv -> inv.getArgument(0));

        LocationService.IngestResult result = service.ingest(new LocationBatchRequest(List.of(req)));

        assertEquals(1, result.received());
        assertEquals(1, result.saved());
        assertEquals(0, result.duplicates());

        ArgumentCaptor<LocationPing> captor = ArgumentCaptor.forClass(LocationPing.class);
        verify(repository).save(captor.capture());
        LocationPing saved = captor.getValue();
        assertNull(saved.getTripId());
        assertEquals(91.8933, saved.getLocation().getX(), 1e-6);
        assertEquals(25.5788, saved.getLocation().getY(), 1e-6);
        assertEquals(4326, saved.getLocation().getSRID());
    }

    @Test
    void ingestBatchSortsByRecordedAt() {
        UUID id1 = UUID.randomUUID();
        UUID id2 = UUID.randomUUID();
        Instant later = Instant.parse("2026-12-23T10:00:30Z");
        Instant earlier = Instant.parse("2026-12-23T10:00:15Z");

        LocationBatchRequest batch = new LocationBatchRequest(List.of(
            new LocationPingRequest(id1, null, 25.58, 91.89, 8.0, 1.0, later),
            new LocationPingRequest(id2, null, 25.57, 91.88, 8.0, 1.0, earlier)
        ));
        when(repository.existsByClientPingId(any())).thenReturn(false);
        when(repository.save(any(LocationPing.class))).thenAnswer(inv -> inv.getArgument(0));

        LocationService.IngestResult result = service.ingest(batch);
        assertEquals(2, result.saved());

        ArgumentCaptor<LocationPing> captor = ArgumentCaptor.forClass(LocationPing.class);
        verify(repository, times(2)).save(captor.capture());
        assertEquals(id2, captor.getAllValues().get(0).getClientPingId());
        assertEquals(id1, captor.getAllValues().get(1).getClientPingId());
    }

    @Test
    void duplicateClientPingIdIsSkippedAndRaceConstraintIsHandled() {
        UUID dupId = UUID.randomUUID();
        UUID raceId = UUID.randomUUID();
        Instant ts = Instant.parse("2026-12-23T10:00:00Z");

        when(repository.existsByClientPingId(dupId)).thenReturn(true);
        when(repository.existsByClientPingId(raceId)).thenReturn(false);
        when(repository.save(any(LocationPing.class))).thenThrow(new DataIntegrityViolationException("unique"));

        LocationBatchRequest batch = new LocationBatchRequest(List.of(
            new LocationPingRequest(dupId, null, 25.5, 91.8, 5.0, 0.0, ts),
            new LocationPingRequest(raceId, null, 25.5, 91.8, 5.0, 0.0, ts.plusSeconds(15))
        ));

        LocationService.IngestResult result = service.ingest(batch);
        assertEquals(2, result.received());
        assertEquals(0, result.saved());
        assertEquals(2, result.duplicates());
    }
}
