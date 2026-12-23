package com.safar.incident;

import com.safar.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class IncidentService {

    private final IncidentRepository incidentRepository;
    private final IncidentEventRepository incidentEventRepository;
    private final IncidentBroadcaster incidentBroadcaster;

    public IncidentService(
            IncidentRepository incidentRepository,
            IncidentEventRepository incidentEventRepository,
            IncidentBroadcaster incidentBroadcaster
    ) {
        this.incidentRepository = incidentRepository;
        this.incidentEventRepository = incidentEventRepository;
        this.incidentBroadcaster = incidentBroadcaster;
    }

    @Transactional(readOnly = true)
    public List<IncidentResponse> listIncidents(IncidentStatus status, IncidentSeverity severity) {
        List<Incident> incidents;
        if (status != null && severity != null) {
            incidents = incidentRepository.findByStatusAndSeverityOrderByCreatedAtDesc(status, severity);
        } else if (status != null) {
            incidents = incidentRepository.findByStatusOrderByCreatedAtDesc(status);
        } else if (severity != null) {
            incidents = incidentRepository.findBySeverityOrderByCreatedAtDesc(severity);
        } else {
            incidents = incidentRepository.findAllByOrderByCreatedAtDesc();
        }
        return incidents.stream().map(IncidentResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public IncidentResponse getIncident(UUID id) {
        return IncidentResponse.from(findIncidentOrThrow(id));
    }

    @Transactional(readOnly = true)
    public List<IncidentEventResponse> getIncidentEvents(UUID id) {
        findIncidentOrThrow(id);
        return incidentEventRepository.findByIncidentIdOrderByCreatedAtAsc(id)
                .stream()
                .map(IncidentEventResponse::from)
                .toList();
    }

    @Transactional
    public IncidentResponse createIncident(CreateIncidentRequest request, String actor) {
        String normalizedType = request.incidentType().trim().toUpperCase();
        String trimmedTitle = request.title().trim();
        String normalizedActor = normalizeActor(actor);

        boolean duplicateOpen = incidentRepository.existsByIncidentTypeAndTitleAndLatitudeAndLongitudeAndStatus(
                normalizedType,
                trimmedTitle,
                request.latitude(),
                request.longitude(),
                IncidentStatus.OPEN
        );
        if (duplicateOpen) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "DUPLICATE_OPEN_INCIDENT",
                    "An open incident with the same type, title, and coordinates already exists"
            );
        }

        Incident incident = new Incident(
                UUID.randomUUID(),
                normalizedType,
                trimmedTitle,
                request.description() != null ? request.description().trim() : null,
                request.latitude(),
                request.longitude(),
                request.severity(),
                IncidentStatus.OPEN,
                request.location() != null ? request.location().trim() : null,
                normalizedActor
        );

        Incident saved = incidentRepository.save(incident);
        IncidentEvent event = new IncidentEvent(
                UUID.randomUUID(),
                saved.getId(),
                "CREATED",
                "Incident created with severity " + saved.getSeverity(),
                normalizedActor
        );
        incidentEventRepository.save(event);

        IncidentBroadcastMessage broadcastMessage = IncidentBroadcastMessage.from(
                saved,
                "CREATED",
                saved.getCreatedAt()
        );
        runAfterCommit(() -> {
            incidentBroadcaster.broadcastIncident(broadcastMessage);
            incidentBroadcaster.broadcastAlert(broadcastMessage);
        });

        return IncidentResponse.from(saved);
    }

    @Transactional
    public IncidentResponse acknowledgeIncident(UUID id, String actor, String note) {
        Incident incident = findIncidentOrThrow(id);
        if (incident.getStatus() != IncidentStatus.OPEN) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "INVALID_STATUS_TRANSITION",
                    "Only OPEN incidents can be acknowledged (current status: " + incident.getStatus() + ")"
            );
        }

        String normalizedActor = normalizeActor(actor);
        incident.setStatus(IncidentStatus.ACKNOWLEDGED);
        Incident saved = incidentRepository.save(incident);

        String description = (note != null && !note.isBlank())
                ? note.trim()
                : "Incident acknowledged by " + normalizedActor;
        incidentEventRepository.save(new IncidentEvent(
                UUID.randomUUID(),
                saved.getId(),
                "ACKNOWLEDGED",
                description,
                normalizedActor
        ));

        IncidentBroadcastMessage broadcastMessage = IncidentBroadcastMessage.from(
                saved,
                "ACKNOWLEDGED",
                saved.getUpdatedAt()
        );
        runAfterCommit(() -> incidentBroadcaster.broadcastIncident(broadcastMessage));

        return IncidentResponse.from(saved);
    }

    @Transactional
    public IncidentResponse resolveIncident(UUID id, String actor, String note) {
        Incident incident = findIncidentOrThrow(id);
        if (incident.getStatus() == IncidentStatus.RESOLVED) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "INVALID_STATUS_TRANSITION",
                    "Incident is already resolved"
            );
        }

        String normalizedActor = normalizeActor(actor);
        Instant now = Instant.now();
        incident.setStatus(IncidentStatus.RESOLVED);
        incident.setResolvedAt(now);
        Incident saved = incidentRepository.save(incident);

        String description = (note != null && !note.isBlank())
                ? note.trim()
                : "Incident resolved by " + normalizedActor;
        incidentEventRepository.save(new IncidentEvent(
                UUID.randomUUID(),
                saved.getId(),
                "RESOLVED",
                description,
                normalizedActor
        ));

        IncidentBroadcastMessage broadcastMessage = IncidentBroadcastMessage.from(
                saved,
                "RESOLVED",
                now
        );
        runAfterCommit(() -> incidentBroadcaster.broadcastIncident(broadcastMessage));

        return IncidentResponse.from(saved);
    }

    @Transactional
    public IncidentResponse updateIncidentStatus(UUID id, IncidentStatus targetStatus, String actor, String note) {
        return switch (targetStatus) {
            case ACKNOWLEDGED -> acknowledgeIncident(id, actor, note);
            case RESOLVED -> resolveIncident(id, actor, note);
            case OPEN -> throw new ApiException(
                    HttpStatus.CONFLICT,
                    "INVALID_STATUS_TRANSITION",
                    "Incidents cannot transition back to OPEN"
            );
        };
    }

    private Incident findIncidentOrThrow(UUID id) {
        return incidentRepository.findById(id)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "INCIDENT_NOT_FOUND",
                        "Incident not found: " + id
                ));
    }

    private String normalizeActor(String actor) {
        if (actor == null || actor.isBlank()) {
            return "system";
        }
        String trimmed = actor.trim();
        return trimmed.length() > 64 ? trimmed.substring(0, 64) : trimmed;
    }

    private void runAfterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }
}
