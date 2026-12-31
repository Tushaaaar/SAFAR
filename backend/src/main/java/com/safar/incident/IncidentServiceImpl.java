package com.safar.incident;

import com.safar.billing.PaymentBillingService;
import com.safar.marketplace.BookingQueryService;
import com.safar.touristid.PinResult;
import com.safar.touristid.TouristInternalView;
import com.safar.touristid.TouristLookupService;
import com.safar.trip.TripQueryService;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Primary
public class IncidentServiceImpl implements IncidentTriggerService {

    public static final String COERCION_SCRIPT_WARNING =
            "COERCION ALERT — Speak calmly, tell caller 'Thank you, alert closed', hang up normally, and dispatch Police silently.";
    private static final List<String> DEDUP_OPEN_STATUSES = List.of("OPEN", "CALLING");
    private static final List<String> ACTIVE_COMMAND_STATUSES = List.of("OPEN", "CALLING", "DISPATCHED");
    private static final Set<String> ALLOWED_STATUS_TRANSITIONS =
            Set.of("OPEN", "CALLING", "DISPATCHED", "RESOLVED", "FALSE_ALARM");
    private static final Set<IncidentType> ESCROW_FREEZE_TYPES = Set.of(
            IncidentType.SOS_POLICE,
            IncidentType.SOS_AMBULANCE,
            IncidentType.SILENT_DISTRESS,
            IncidentType.PIN_LOCKOUT_ALERT
    );
    private static final int MAX_PIN_ATTEMPTS = 3;
    private static final GeometryFactory GEOMETRY_FACTORY = new GeometryFactory(new PrecisionModel(), 4326);

    private final IncidentRepository incidentRepository;
    private final IncidentEventRepository incidentEventRepository;
    private final IncidentBroadcaster incidentBroadcaster;
    private final TouristLookupService touristLookupService;
    private final TripQueryService tripQueryService;
    private final BookingQueryService bookingQueryService;
    private final PaymentBillingService paymentBillingService;

    public IncidentServiceImpl(IncidentRepository incidentRepository,
                               IncidentEventRepository incidentEventRepository,
                               IncidentBroadcaster incidentBroadcaster,
                               TouristLookupService touristLookupService,
                               TripQueryService tripQueryService) {
        this(incidentRepository, incidentEventRepository, incidentBroadcaster, touristLookupService, tripQueryService,
                (BookingQueryService) null, (PaymentBillingService) null);
    }

    public IncidentServiceImpl(IncidentRepository incidentRepository,
                               IncidentEventRepository incidentEventRepository,
                               IncidentBroadcaster incidentBroadcaster,
                               TouristLookupService touristLookupService,
                               TripQueryService tripQueryService,
                               BookingQueryService bookingQueryService,
                               PaymentBillingService paymentBillingService) {
        this.incidentRepository = incidentRepository;
        this.incidentEventRepository = incidentEventRepository;
        this.incidentBroadcaster = incidentBroadcaster;
        this.touristLookupService = touristLookupService;
        this.tripQueryService = tripQueryService;
        this.bookingQueryService = bookingQueryService;
        this.paymentBillingService = paymentBillingService;
    }

    @Autowired
    public IncidentServiceImpl(IncidentRepository incidentRepository,
                               IncidentEventRepository incidentEventRepository,
                               IncidentBroadcaster incidentBroadcaster,
                               TouristLookupService touristLookupService,
                               TripQueryService tripQueryService,
                               Optional<BookingQueryService> bookingQueryService,
                               Optional<PaymentBillingService> paymentBillingService) {
        this(incidentRepository, incidentEventRepository, incidentBroadcaster, touristLookupService, tripQueryService,
                bookingQueryService.orElse(null), paymentBillingService.orElse(null));
    }

    @Override
    @Transactional
    public UUID raise(IncidentType type, UUID touristId, UUID tripId, double lat, double lng, String note) {
        Point point = GEOMETRY_FACTORY.createPoint(new Coordinate(lng, lat));
        point.setSRID(4326);

        Optional<Incident> existingOpt =
                incidentRepository.findFirstByTouristIdAndTypeAndStatusIn(touristId, type, DEDUP_OPEN_STATUSES);
        if (existingOpt.isPresent()) {
            Incident existing = existingOpt.get();
            existing.setLastPoint(point);
            if (note != null && !note.isBlank()) {
                existing.setSummaryNote(note);
            }
            incidentRepository.save(existing);
            incidentEventRepository.save(new IncidentEvent(existing.getId(), null, "PING_UPDATED", note));
            broadcastIncident(existing);
            return existing.getId();
        }

        Incident created = new Incident(
                UUID.randomUUID(),
                touristId,
                tripId,
                type,
                severityFor(type),
                "OPEN",
                point,
                null,
                note
        );
        incidentRepository.save(created);
        incidentEventRepository.save(new IncidentEvent(created.getId(), null, "INCIDENT_CREATED", note));
        freezeEscrowIfSafetyCritical(created);
        broadcastIncident(created);
        return created.getId();
    }

    @Transactional
    public UUID raiseWithDriverContact(IncidentType type,
                                       UUID touristId,
                                       UUID tripId,
                                       double lat,
                                       double lng,
                                       String driverPhone,
                                       String note) {
        Point point = GEOMETRY_FACTORY.createPoint(new Coordinate(lng, lat));
        point.setSRID(4326);

        Optional<Incident> existingOpt =
                incidentRepository.findFirstByTouristIdAndTypeAndStatusIn(touristId, type, DEDUP_OPEN_STATUSES);
        if (existingOpt.isPresent()) {
            return existingOpt.get().getId();
        }
        Incident created = new Incident(
                UUID.randomUUID(),
                touristId,
                tripId,
                type,
                severityFor(type),
                "OPEN",
                point,
                driverPhone,
                note
        );
        incidentRepository.save(created);
        incidentEventRepository.save(new IncidentEvent(created.getId(), null, "INCIDENT_CREATED", note));
        freezeEscrowIfSafetyCritical(created);
        broadcastIncident(created);
        return created.getId();
    }

    @Override
    @Transactional(readOnly = true)
    public Set<IncidentType> findOpenIncidentTypes(UUID touristId) {
        return incidentRepository.findByTouristIdAndStatusIn(touristId, DEDUP_OPEN_STATUSES)
                .stream()
                .map(Incident::getType)
                .collect(Collectors.toSet());
    }

    @Transactional
    public IncidentAlertDto triggerTouristSos(UUID userIdOrTouristId, SosTriggerRequest request) {
        UUID touristId = resolveTouristId(userIdOrTouristId);
        IncidentType type = "SOS_AMBULANCE".equalsIgnoreCase(request.type())
                ? IncidentType.SOS_AMBULANCE
                : IncidentType.SOS_POLICE;
        String note = (request.note() != null && !request.note().isBlank())
                ? request.note().trim()
                : "Tourist triggered emergency " + type.name();
        UUID incidentId = raise(type, touristId, request.tripId(), request.lat(), request.lng(), note);
        Incident incident = incidentRepository.findById(incidentId).orElseThrow();
        return toAlertDto(incident);
    }

    @Transactional(readOnly = true)
    public List<TouristAlertView> listActiveAlertsForTourist(UUID userIdOrTouristId) {
        UUID touristId = resolveTouristId(userIdOrTouristId);
        // SEC-4: Never surface SILENT_DISTRESS or DISPATCHED stealth alerts on a potentially watched tourist screen
        return incidentRepository.findByTouristIdAndStatusIn(touristId, DEDUP_OPEN_STATUSES)
                .stream()
                .filter(i -> i.getType() != IncidentType.SILENT_DISTRESS && i.getType() != IncidentType.PIN_LOCKOUT_ALERT)
                .map(i -> new TouristAlertView(
                        i.getId(),
                        i.getType().name(),
                        i.getSeverity(),
                        i.getStatus(),
                        i.getLastPoint() != null ? i.getLastPoint().getY() : null,
                        i.getLastPoint() != null ? i.getLastPoint().getX() : null,
                        i.getSummaryNote(),
                        !i.isPinLocked(),
                        i.getCreatedAt()
                ))
                .toList();
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public TouristPinAckResponse acknowledgeByTourist(UUID incidentId, UUID userIdOrTouristId, String rawPin) {
        UUID touristId = resolveTouristId(userIdOrTouristId);
        Incident incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Alert not found"));

        if (!incident.getTouristId().equals(touristId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Alert does not belong to this tourist");
        }
        if (incident.isPinLocked()) {
            throw new ResponseStatusException(HttpStatus.LOCKED, "PIN verification is locked after 3 invalid attempts");
        }

        PinResult pinResult = touristLookupService.evaluatePin(incident.getTouristId(), rawPin);
        if (pinResult == PinResult.SAFE) {
            incident.setStatus("FALSE_ALARM");
            incident.setResolvedAt(Instant.now());
            incidentRepository.save(incident);
            incidentEventRepository.save(new IncidentEvent(
                    incident.getId(), userIdOrTouristId, "TOURIST_SAFE_PIN_ACK", "Tourist cleared alert with Safe PIN"
            ));
            broadcastIncident(incident);
            return TouristPinAckResponse.NEUTRAL_ACK;
        }

        if (pinResult == PinResult.DISTRESS) {
            // SEC-4 / P12: Return byte-identical calm response to watched tourist screen while silently dispatching Police!
            incident.setType(IncidentType.SILENT_DISTRESS);
            incident.setSeverity("CRITICAL");
            incident.setStatus("DISPATCHED");
            incident.setAssignedUnit("SILENT_POLICE_DISPATCH");
            incident.setSummaryNote("COERCED SILENT DISTRESS PIN entered on tourist device");
            incidentRepository.save(incident);
            incidentEventRepository.save(new IncidentEvent(
                    incident.getId(),
                    userIdOrTouristId,
                    "TOURIST_DISTRESS_CAMOUFLAGED",
                    "Distress PIN entered — tourist screen camouflaged green, Police silently dispatched"
            ));
            freezeEscrowIfSafetyCritical(incident);
            broadcastIncident(incident);
            return TouristPinAckResponse.NEUTRAL_ACK;
        }

        handleInvalidPinAttempt(incident, userIdOrTouristId);
        throw new IllegalStateException("Unreachable");
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public OfficerPinVerifyResponse verifyPinByOfficer(UUID incidentId, UUID officerUserId, String rawPin) {
        Incident incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Incident not found"));
        if (incident.isPinLocked()) {
            throw new ResponseStatusException(HttpStatus.LOCKED, "PIN verification is locked after 3 invalid attempts");
        }

        PinResult pinResult = touristLookupService.evaluatePin(incident.getTouristId(), rawPin);
        if (pinResult == PinResult.SAFE) {
            incident.setStatus("FALSE_ALARM");
            incident.setResolvedAt(Instant.now());
            incidentRepository.save(incident);
            incidentEventRepository.save(new IncidentEvent(
                    incident.getId(), officerUserId, "OFFICER_SAFE_PIN_VERIFIED", "Officer verified Safe PIN over voice call"
            ));
            broadcastIncident(incident);
            return new OfficerPinVerifyResponse(
                    incident.getId(), "SAFE", incident.getStatus(), false, incident.getPinAttempts(), null
            );
        }

        if (pinResult == PinResult.DISTRESS) {
            incident.setType(IncidentType.SILENT_DISTRESS);
            incident.setSeverity("CRITICAL");
            incident.setStatus("DISPATCHED");
            incident.setAssignedUnit("SILENT_POLICE_DISPATCH");
            incident.setSummaryNote("COERCION DETECTED during Officer voice PIN verification");
            incidentRepository.save(incident);
            incidentEventRepository.save(new IncidentEvent(
                    incident.getId(), officerUserId, "OFFICER_DISTRESS_PIN_DETECTED", COERCION_SCRIPT_WARNING
            ));
            freezeEscrowIfSafetyCritical(incident);
            broadcastIncident(incident);
            return new OfficerPinVerifyResponse(
                    incident.getId(),
                    "DISTRESS",
                    incident.getStatus(),
                    false,
                    incident.getPinAttempts(),
                    COERCION_SCRIPT_WARNING
            );
        }

        handleInvalidPinAttempt(incident, officerUserId);
        throw new IllegalStateException("Unreachable");
    }

    @Transactional(readOnly = true)
    public List<IncidentAlertDto> listIncidentsForSafety(String statusesCsv) {
        List<String> statuses = (statusesCsv == null || statusesCsv.isBlank())
                ? ACTIVE_COMMAND_STATUSES
                : Arrays.stream(statusesCsv.split(","))
                        .map(s -> s.trim().toUpperCase(Locale.ROOT))
                        .filter(s -> !s.isEmpty())
                        .toList();
        List<Incident> rows = incidentRepository.findByStatusInOrderByCreatedAtDesc(statuses);
        if (rows.isEmpty()) {
            return List.of();
        }
        Set<UUID> touristIds = rows.stream().map(Incident::getTouristId).collect(Collectors.toSet());
        java.util.Map<UUID, TouristInternalView> touristsById = touristLookupService.findByIds(touristIds);
        return rows.stream()
                .map(inc -> {
                    TouristInternalView t = touristsById.get(inc.getTouristId());
                    return IncidentAlertDto.fromEntity(
                            inc,
                            t != null ? t.touristCode() : null,
                            t != null ? t.fullName() : null
                    );
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public IncidentDetailDto getIncidentDetail(UUID incidentId) {
        Incident incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Incident not found"));
        TouristInternalView tourist = touristLookupService.findById(incident.getTouristId()).orElse(null);

        List<IncidentEventDto> events = incidentEventRepository.findByIncidentIdOrderByCreatedAtAsc(incidentId)
                .stream()
                .map(e -> new IncidentEventDto(
                        e.getId(), e.getIncidentId(), e.getActorUserId(), e.getEventType(), e.getNotes(), e.getCreatedAt()
                ))
                .toList();

        return new IncidentDetailDto(
                incident.getId(),
                incident.getType().name(),
                incident.getSeverity(),
                incident.getStatus(),
                incident.getTouristId(),
                tourist != null ? tourist.touristCode() : null,
                tourist != null ? tourist.fullName() : null,
                tourist != null ? tourist.phone() : null,
                tourist != null ? tourist.emergencyContact() : null,
                incident.getTripId(),
                incident.getLastPoint() != null ? incident.getLastPoint().getY() : null,
                incident.getLastPoint() != null ? incident.getLastPoint().getX() : null,
                incident.getDriverPhone(),
                incident.getPinAttempts(),
                incident.isPinLocked(),
                incident.getAssignedUnit(),
                incident.getSummaryNote(),
                incident.getCreatedAt(),
                incident.getResolvedAt(),
                events
        );
    }

    @Transactional
    public IncidentDetailDto updateIncident(UUID incidentId, UUID officerUserId, UpdateIncidentRequest request) {
        String target = request.status().trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_STATUS_TRANSITIONS.contains(target)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported incident status: " + target);
        }
        Incident incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Incident not found"));

        incident.setStatus(target);
        if (request.assignedUnit() != null && !request.assignedUnit().isBlank()) {
            incident.setAssignedUnit(request.assignedUnit().trim());
        }
        if ("RESOLVED".equals(target) || "FALSE_ALARM".equals(target)) {
            incident.setResolvedAt(Instant.now());
        }
        incidentRepository.save(incident);
        incidentEventRepository.save(new IncidentEvent(
                incident.getId(),
                officerUserId,
                "STATUS_" + target,
                request.note() != null ? request.note().trim() : ("Updated status to " + target)
        ));
        broadcastIncident(incident);
        return getIncidentDetail(incidentId);
    }

    private void handleInvalidPinAttempt(Incident incident, UUID actorUserId) {
        incident.incrementPinAttempts();
        int attempts = incident.getPinAttempts();
        if (attempts >= MAX_PIN_ATTEMPTS) {
            incident.setPinLocked(true);
            incidentRepository.save(incident);
            incidentEventRepository.save(new IncidentEvent(
                    incident.getId(), actorUserId, "PIN_LOCKED", "Locked after 3 failed PIN attempts"
            ));
            double lat = incident.getLastPoint() != null ? incident.getLastPoint().getY() : 25.5788;
            double lng = incident.getLastPoint() != null ? incident.getLastPoint().getX() : 91.8933;
            raise(
                    IncidentType.PIN_LOCKOUT_ALERT,
                    incident.getTouristId(),
                    incident.getTripId(),
                    lat,
                    lng,
                    "3 consecutive invalid Dual-PIN attempts on incident " + incident.getId()
            );
            throw new ResponseStatusException(HttpStatus.LOCKED, "PIN locked after 3 invalid attempts");
        }
        incidentRepository.save(incident);
        incidentEventRepository.save(new IncidentEvent(
                incident.getId(), actorUserId, "PIN_INVALID_ATTEMPT", "Failed attempt " + attempts + " of " + MAX_PIN_ATTEMPTS
        ));
        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Invalid PIN (" + (MAX_PIN_ATTEMPTS - attempts) + " attempts remaining)"
        );
    }

    private UUID resolveTouristId(UUID userIdOrTouristId) {
        return touristLookupService.findById(userIdOrTouristId)
                .map(TouristInternalView::id)
                .orElse(userIdOrTouristId);
    }

    private void freezeEscrowIfSafetyCritical(Incident incident) {
        if (bookingQueryService == null || paymentBillingService == null) {
            return;
        }
        if (!ESCROW_FREEZE_TYPES.contains(incident.getType())) {
            return;
        }
        bookingQueryService.findActiveBookingToHold(incident.getTouristId(), incident.getTripId())
                .ifPresent(bookingId -> paymentBillingService.holdSettlementForSafetyIncident(
                        bookingId,
                        incident.getId(),
                        "Auto-frozen due to safety incident: " + incident.getType().name()
                ));
    }

    private void broadcastIncident(Incident incident) {
        incidentBroadcaster.broadcast(toAlertDto(incident));
    }

    private IncidentAlertDto toAlertDto(Incident incident) {
        Optional<TouristInternalView> touristOpt = touristLookupService.findById(incident.getTouristId());
        String code = touristOpt.map(TouristInternalView::touristCode).orElse(null);
        String name = touristOpt.map(TouristInternalView::fullName).orElse(null);
        return IncidentAlertDto.fromEntity(incident, code, name);
    }

    private static String severityFor(IncidentType type) {
        return switch (type) {
            case SOS_POLICE, SOS_AMBULANCE, SILENT_DISTRESS, PIN_LOCKOUT_ALERT -> "CRITICAL";
            case ROUTE_DEVIATION, RISK_ZONE, SIGNAL_LOSS -> "HIGH";
            case ANOMALY_ALERT -> "MEDIUM";
        };
    }
}
