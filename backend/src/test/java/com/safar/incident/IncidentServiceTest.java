package com.safar.incident;

import com.safar.common.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IncidentServiceTest {

    @Mock
    private IncidentRepository incidentRepository;

    @Mock
    private IncidentEventRepository incidentEventRepository;

    @Mock
    private IncidentBroadcaster incidentBroadcaster;

    private IncidentService incidentService;

    @BeforeEach
    void setUp() {
        incidentService = new IncidentService(incidentRepository, incidentEventRepository, incidentBroadcaster);
    }

    @Test
    void createIncidentPersistsEntityRecordsEventAndBroadcasts() {
        CreateIncidentRequest request = new CreateIncidentRequest(
                "sos",
                "Emergency SOS near Police Bazar",
                "Tourist pressed SOS button",
                25.5788,
                91.8933,
                IncidentSeverity.CRITICAL,
                "Police Bazar, Shillong"
        );

        when(incidentRepository.existsByIncidentTypeAndTitleAndLatitudeAndLongitudeAndStatus(
                "SOS", "Emergency SOS near Police Bazar", 25.5788, 91.8933, IncidentStatus.OPEN))
                .thenReturn(false);
        when(incidentRepository.save(any(Incident.class))).thenAnswer(inv -> inv.getArgument(0));
        when(incidentEventRepository.save(any(IncidentEvent.class))).thenAnswer(inv -> inv.getArgument(0));

        IncidentResponse response = incidentService.createIncident(request, "booth1");

        assertThat(response.incidentType()).isEqualTo("SOS");
        assertThat(response.status()).isEqualTo(IncidentStatus.OPEN);
        assertThat(response.severity()).isEqualTo(IncidentSeverity.CRITICAL);
        assertThat(response.reportedBy()).isEqualTo("booth1");

        ArgumentCaptor<IncidentEvent> eventCaptor = ArgumentCaptor.forClass(IncidentEvent.class);
        verify(incidentEventRepository).save(eventCaptor.capture());
        assertThat(eventCaptor.getValue().getEventType()).isEqualTo("CREATED");
        assertThat(eventCaptor.getValue().getActor()).isEqualTo("booth1");

        verify(incidentBroadcaster).broadcastIncident(any(IncidentBroadcastMessage.class));
        verify(incidentBroadcaster).broadcastAlert(any(IncidentBroadcastMessage.class));
    }

    @Test
    void createIncidentRejectsDuplicateOpenIncidentWithoutBroadcasting() {
        CreateIncidentRequest request = new CreateIncidentRequest(
                "SOS",
                "Duplicate SOS",
                null,
                25.5788,
                91.8933,
                IncidentSeverity.HIGH,
                "Shillong"
        );

        when(incidentRepository.existsByIncidentTypeAndTitleAndLatitudeAndLongitudeAndStatus(
                "SOS", "Duplicate SOS", 25.5788, 91.8933, IncidentStatus.OPEN))
                .thenReturn(true);

        assertThatThrownBy(() -> incidentService.createIncident(request, "booth1"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("already exists");

        verify(incidentRepository, never()).save(any());
        verify(incidentBroadcaster, never()).broadcastIncident(any());
        verify(incidentBroadcaster, never()).broadcastAlert(any());
    }

    @Test
    void acknowledgeAndResolveTransitionStatusAndRecordEvents() {
        UUID id = UUID.randomUUID();
        Incident incident = new Incident(
                id,
                "ROUTE_DEVIATION",
                "Cab route deviation",
                "Deviated 700m",
                25.58,
                91.89,
                IncidentSeverity.HIGH,
                IncidentStatus.OPEN,
                "Laitumkhrah, Shillong",
                "system"
        );

        when(incidentRepository.findById(id)).thenReturn(Optional.of(incident));
        when(incidentRepository.save(any(Incident.class))).thenAnswer(inv -> inv.getArgument(0));
        when(incidentEventRepository.save(any(IncidentEvent.class))).thenAnswer(inv -> inv.getArgument(0));

        IncidentResponse ack = incidentService.acknowledgeIncident(id, "safety1", "Unit dispatched");
        assertThat(ack.status()).isEqualTo(IncidentStatus.ACKNOWLEDGED);

        IncidentResponse resolved = incidentService.resolveIncident(id, "safety1", "All clear");
        assertThat(resolved.status()).isEqualTo(IncidentStatus.RESOLVED);
        assertThat(resolved.resolvedAt()).isNotNull();

        ArgumentCaptor<IncidentEvent> eventCaptor = ArgumentCaptor.forClass(IncidentEvent.class);
        verify(incidentEventRepository, org.mockito.Mockito.times(2)).save(eventCaptor.capture());
        List<IncidentEvent> events = eventCaptor.getAllValues();
        assertThat(events).extracting(IncidentEvent::getEventType).containsExactly("ACKNOWLEDGED", "RESOLVED");
    }
}
