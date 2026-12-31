package com.safar.common;

import com.safar.auth.AuthPrincipal;
import com.safar.auth.Role;
import com.safar.common.WorkspaceBootstrapDto.NavItemDto;
import com.safar.incident.IncidentTriggerService;
import com.safar.marketplace.BookingQueryService;
import com.safar.marketplace.OperatorOrgSummaryView;
import com.safar.touristid.TouristInternalView;
import com.safar.touristid.TouristLookupService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class WorkspaceBootstrapService {

    private final TouristLookupService touristLookupService;
    private final BookingQueryService bookingQueryService;
    private final IncidentTriggerService incidentTriggerService;

    public WorkspaceBootstrapService(TouristLookupService touristLookupService,
                                     BookingQueryService bookingQueryService,
                                     IncidentTriggerService incidentTriggerService) {
        this.touristLookupService = touristLookupService;
        this.bookingQueryService = bookingQueryService;
        this.incidentTriggerService = incidentTriggerService;
    }

    public WorkspaceBootstrapDto bootstrapFor(AuthPrincipal principal) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }

        Role role = principal.role();
        String subRole = principal.subRole() != null ? principal.subRole().trim().toUpperCase(Locale.ROOT) : "";

        if (role == Role.TOURIST) {
            return buildTouristWorkspace(principal);
        }

        if (role == Role.SAFETY) {
            if ("BOOTH".equals(subRole)) {
                return buildBoothWorkspace();
            }
            return buildPoliceWorkspace();
        }

        if (role == Role.OPERATOR) {
            OperatorOrgSummaryView org = bookingQueryService.findOrgSummaryByOwnerUserId(principal.userId()).orElse(null);
            return switch (subRole) {
                case "CAB" -> buildCabWorkspace(org);
                case "BIKE" -> buildBikeWorkspace(org);
                default -> buildHotelWorkspace(org);
            };
        }

        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Unsupported role configuration");
    }

    private WorkspaceBootstrapDto buildTouristWorkspace(AuthPrincipal principal) {
        Map<String, Object> metrics = new LinkedHashMap<>();
        TouristInternalView profile = touristLookupService.findById(principal.userId()).orElse(null);
        if (profile != null) {
            metrics.put("touristCode", profile.touristCode());
            metrics.put("fullName", profile.fullName());
            metrics.put("nationality", profile.nationality());
            metrics.put("status", profile.status());
            metrics.put("chainSyncStatus", profile.chainSyncStatus());
            metrics.put("trackingConsent", profile.trackingConsent());
            metrics.put("openAlertsCount", incidentTriggerService.findOpenIncidentTypes(profile.id()).size());
        }
        return new WorkspaceBootstrapDto(
                "TOURIST",
                "TOURIST",
                "Meghalaya Highland Sovereign Travel Pass",
                "Escrow-Protected Stays, Monitored Corridor Cabs & 1-Tap Police Safety Shield",
                "/tourist/explore",
                List.of(new NavItemDto("/tourist/explore", "Highland Pass & Marketplace", "ESCROW")),
                null,
                List.of(),
                null,
                metrics
        );
    }

    private WorkspaceBootstrapDto buildBoothWorkspace() {
        Map<String, Object> metrics = new LinkedHashMap<>(touristLookupService.countSummaryStats());
        metrics.put("station", "Guwahati Airport / Umling Entry Kiosk");
        return new WorkspaceBootstrapDto(
                "BOOTH",
                "BOOTH",
                "Border & Airport Digital ID Kiosk",
                "AES-256-GCM Encrypted KYC Intake · Blind-Index Deduplication · Blockchain Outbox",
                "/safety/booth",
                List.of(new NavItemDto("/safety/booth", "Digital Pass Intake & Registry", "KIOSK")),
                null,
                List.of(),
                null,
                metrics
        );
    }

    private WorkspaceBootstrapDto buildPoliceWorkspace() {
        Map<String, Object> metrics = new LinkedHashMap<>(touristLookupService.countSummaryStats());
        metrics.put("commandSector", "Shillong · Mawkdok · Sohra Tactical Corridor");
        return new WorkspaceBootstrapDto(
                "POLICE",
                "POLICE",
                "Meghalaya Police Tactical & State Revenue Command",
                "Real-Time STOMP Dispatch · Voice Coercion Shield · Blockchain Tamper & Double-Entry Escrow Ledger",
                "/safety/map",
                List.of(
                        new NavItemDto("/safety/map", "Tactical Command Map", "LIVE"),
                        new NavItemDto("/safety/incidents", "Incident Dossiers & Geofences", null),
                        new NavItemDto("/safety/audit", "On-Chain Tamper & AI Score", "P16"),
                        new NavItemDto("/safety/revenue", "State Escrow & Revenue Ledger", "INR")
                ),
                null,
                List.of(),
                null,
                metrics
        );
    }

    private WorkspaceBootstrapDto buildHotelWorkspace(OperatorOrgSummaryView org) {
        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("escrowReleaseRule", "Instant release upon signed QR check-in (HOTEL_CHECKIN)");
        metrics.put("statutoryForm", "FRRO Foreign Guest Form III (24h Window)");
        return new WorkspaceBootstrapDto(
                "HOTEL",
                "HOTEL",
                org != null ? org.orgName() : "Heritage Homestay Reception Desk",
                "Zero-PII Guest Check-In · Automatic FRRO Form III · Homestay & Guided Tour Escrow",
                "/operator/verify",
                List.of(
                        new NavItemDto("/operator/verify", "Guest QR Check-In", "ZERO-PII"),
                        new NavItemDto("/operator/listings", "Stays & Guided Tours", null),
                        new NavItemDto("/operator/payouts", "Escrow Settlements", null)
                ),
                "HOTEL_CHECKIN",
                List.of("HOTEL", "TOUR"),
                org,
                metrics
        );
    }

    private WorkspaceBootstrapDto buildCabWorkspace(OperatorOrgSummaryView org) {
        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("escrowReleaseRule", "Released upon safe corridor arrival (COMPLETED)");
        metrics.put("corridorGuard", "500m PostGIS route deviation + 180s dead-zone watchdog");
        return new WorkspaceBootstrapDto(
                "CAB",
                "CAB",
                org != null ? org.orgName() : "Corridor Safe Cab Dispatch Console",
                "PostGIS Route Assignment · Live Passenger Boarding · Hill Corridor Telemetry & Fleet Escrow",
                "/operator/trips",
                List.of(
                        new NavItemDto("/operator/trips", "Corridor Dispatch & GPS", "POSTGIS"),
                        new NavItemDto("/operator/verify", "Passenger Boarding QR", null),
                        new NavItemDto("/operator/listings", "Cab Route Tariffs", null),
                        new NavItemDto("/operator/payouts", "Fleet Escrow Payouts", null)
                ),
                "CAB_BOARDING",
                List.of("CAB"),
                org,
                metrics
        );
    }

    private WorkspaceBootstrapDto buildBikeWorkspace(OperatorOrgSummaryView org) {
        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("escrowReleaseRule", "2-Step Lock: Signed QR Scan + Tourist 6-Digit Handover OTP");
        metrics.put("maxOtpAttempts", 3);
        return new WorkspaceBootstrapDto(
                "BIKE",
                "BIKE",
                org != null ? org.orgName() : "Adventure Bike Dual-Factor Rental Desk",
                "2-Step Anti-Fraud Handover: Zero-PII QR Check + 6-Digit Tourist Inspection OTP",
                "/operator/verify",
                List.of(
                        new NavItemDto("/operator/verify", "2-Step QR + OTP Handover", "6-DIGIT OTP"),
                        new NavItemDto("/operator/listings", "Rental Fleet Tariffs", null),
                        new NavItemDto("/operator/payouts", "Rental Escrow Payouts", null)
                ),
                "BIKE_RENTAL",
                List.of("BIKE"),
                org,
                metrics
        );
    }
}
