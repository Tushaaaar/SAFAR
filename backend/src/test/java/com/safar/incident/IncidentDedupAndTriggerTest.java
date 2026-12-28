package com.safar.incident;

import com.safar.touristid.TouristLookupService;
import com.safar.trip.TripQueryService;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class IncidentDedupAndTriggerTest {

    @Test
    void deduplicatesConcurrentOpenIncidentsOfSameTypePerTourist() {
        IncidentRepository incRepo = mock(IncidentRepository.class);
        IncidentEventRepository eventRepo = mock(IncidentEventRepository.class);
        IncidentBroadcaster broadcaster = mock(IncidentBroadcaster.class);
        TouristLookupService lookup = mock(TouristLookupService.class);
        TripQueryService tripQuery = mock(TripQueryService.class);

        Map<UUID, Incident> store = new ConcurrentHashMap<>();
        List<IncidentEvent> events = new ArrayList<>();

        when(incRepo.save(any(Incident.class))).thenAnswer(inv -> {
            Incident inc = inv.getArgument(0);
            store.put(inc.getId(), inc);
            return inc;
        });
        when(incRepo.findFirstByTouristIdAndTypeAndStatusIn(any(), any(), any()))
                .thenAnswer(inv -> {
                    UUID tid = inv.getArgument(0);
                    IncidentType type = inv.getArgument(1);
                    Collection<String> statuses = inv.getArgument(2);
                    return store.values().stream()
                            .filter(i -> i.getTouristId().equals(tid) && i.getType() == type && statuses.contains(i.getStatus()))
                            .findFirst();
                });
        when(eventRepo.save(any(IncidentEvent.class))).thenAnswer(inv -> {
            IncidentEvent e = inv.getArgument(0);
            events.add(e);
            return e;
        });
        when(lookup.findById(any(UUID.class))).thenReturn(Optional.empty());

        IncidentServiceImpl service = new IncidentServiceImpl(incRepo, eventRepo, broadcaster, lookup, tripQuery);
        UUID touristId = UUID.randomUUID();

        UUID id1 = service.raise(IncidentType.SOS_POLICE, touristId, null, 25.5788, 91.8933, "First tap");
        UUID id2 = service.raise(IncidentType.SOS_POLICE, touristId, null, 25.5795, 91.8940, "Repeated tap");

        assertThat(id2).isEqualTo(id1);
        assertThat(store).hasSize(1);
        assertThat(events).hasSize(2);
    }
}
