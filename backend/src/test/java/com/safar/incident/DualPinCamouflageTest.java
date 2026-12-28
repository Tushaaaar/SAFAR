package com.safar.incident;

import com.safar.auth.JwtAuthFilter;
import com.safar.auth.JwtService;
import com.safar.auth.LoginRateLimitFilter;
import com.safar.auth.Role;
import com.safar.auth.User;
import com.safar.auth.UserRepository;
import com.safar.auth.UserStatusCache;
import com.safar.common.GlobalExceptionHandler;
import com.safar.config.SecurityConfig;
import com.safar.touristid.PinResult;
import com.safar.touristid.TouristInternalView;
import com.safar.touristid.TouristLookupService;
import com.safar.touristid.TouristProfileRepository;
import com.safar.trip.TripQueryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {TouristAlertController.class, SafetyIncidentController.class})
@AutoConfigureMockMvc
@Import({
        SecurityConfig.class,
        JwtService.class,
        JwtAuthFilter.class,
        UserStatusCache.class,
        LoginRateLimitFilter.class,
        GlobalExceptionHandler.class,
        IncidentServiceImpl.class
})
class DualPinCamouflageTest {

    private static final UUID TOURIST_USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111105");
    private static final UUID POLICE_USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111102");
    private static final UUID TOURIST_ID = UUID.fromString("22222222-2222-2222-2222-222222222201");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UserStatusCache userStatusCache;

    @Autowired
    private IncidentServiceImpl incidentService;

    @MockitoBean
    private IncidentRepository incidentRepository;

    @MockitoBean
    private IncidentEventRepository incidentEventRepository;

    @MockitoBean
    private IncidentBroadcaster incidentBroadcaster;

    @MockitoBean
    private TouristLookupService touristLookupService;

    @MockitoBean
    private TripQueryService tripQueryService;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private TouristProfileRepository touristProfileRepository;

    private final Map<UUID, Incident> incidents = new ConcurrentHashMap<>();
    private final List<IncidentEvent> events = new ArrayList<>();
    private String touristBearer;
    private String policeBearer;

    @BeforeEach
    void setUp() {
        incidents.clear();
        events.clear();
        userStatusCache.clearAll();

        User touristUser = new User(TOURIST_USER_ID, "tourist1", "hash", Role.TOURIST, null, true);
        User policeUser = new User(POLICE_USER_ID, "police1", "hash", Role.SAFETY, "POLICE", true);
        when(userRepository.findById(TOURIST_USER_ID)).thenReturn(Optional.of(touristUser));
        when(userRepository.findById(POLICE_USER_ID)).thenReturn(Optional.of(policeUser));

        TouristInternalView view = new TouristInternalView(
                TOURIST_ID, "SAFAR-2026-0001", "Emily Watson", "GB", true, "PASSPORT",
                "48cb", null, "+44-7700-900123", "+44-7700-900999", true, "ACTIVE",
                Instant.parse("2027-12-31T23:59:59Z"), "8c53", "ANCHORED", "0x1"
        );
        when(touristLookupService.findById(TOURIST_ID)).thenReturn(Optional.of(view));
        when(touristLookupService.findById(TOURIST_USER_ID)).thenReturn(Optional.of(view));
        when(touristLookupService.evaluatePin(TOURIST_ID, "1234")).thenReturn(PinResult.SAFE);
        when(touristLookupService.evaluatePin(TOURIST_ID, "9999")).thenReturn(PinResult.DISTRESS);
        when(touristLookupService.evaluatePin(TOURIST_ID, "0000")).thenReturn(PinResult.INVALID);

        when(incidentRepository.save(any(Incident.class))).thenAnswer(inv -> {
            Incident inc = inv.getArgument(0);
            incidents.put(inc.getId(), inc);
            return inc;
        });
        when(incidentRepository.findById(any(UUID.class))).thenAnswer(inv -> Optional.ofNullable(incidents.get(inv.getArgument(0))));
        when(incidentRepository.findFirstByTouristIdAndTypeAndStatusIn(any(), any(), any()))
                .thenAnswer(inv -> {
                    UUID tid = inv.getArgument(0);
                    IncidentType type = inv.getArgument(1);
                    Collection<String> statuses = inv.getArgument(2);
                    return incidents.values().stream()
                            .filter(i -> i.getTouristId().equals(tid) && i.getType() == type && statuses.contains(i.getStatus()))
                            .findFirst();
                });
        when(incidentRepository.findByTouristIdAndStatusIn(any(), any()))
                .thenAnswer(inv -> {
                    UUID tid = inv.getArgument(0);
                    Collection<String> statuses = inv.getArgument(1);
                    return incidents.values().stream()
                            .filter(i -> i.getTouristId().equals(tid) && statuses.contains(i.getStatus()))
                            .toList();
                });
        when(incidentEventRepository.save(any(IncidentEvent.class))).thenAnswer(inv -> {
            IncidentEvent ev = inv.getArgument(0);
            events.add(ev);
            return ev;
        });
        when(incidentEventRepository.findByIncidentIdOrderByCreatedAtAsc(any(UUID.class)))
                .thenAnswer(inv -> {
                    UUID iid = inv.getArgument(0);
                    return events.stream().filter(e -> e.getIncidentId().equals(iid)).toList();
                });

        touristBearer = "Bearer " + jwtService.issueToken(touristUser).token();
        policeBearer = "Bearer " + jwtService.issueToken(policeUser).token();
    }

    @Test
    void returnsByteIdenticalHttp200OnSafeVsDistressPinWhileSilentlyDispatchingPoliceAndHidingFromTouristFeed() throws Exception {
        UUID incSafe = incidentService.raise(IncidentType.ROUTE_DEVIATION, TOURIST_ID, null, 25.5788, 91.8933, "Deviation 1");
        byte[] safeBytes = mockMvc.perform(post("/api/tourist/alerts/" + incSafe + "/ack-pin")
                        .header("Authorization", touristBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pin\":\"1234\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACKNOWLEDGED"))
                .andExpect(jsonPath("$.message").value("Alert cleared."))
                .andReturn().getResponse().getContentAsByteArray();

        UUID incDistress = incidentService.raise(IncidentType.SIGNAL_LOSS, TOURIST_ID, null, 25.5800, 91.8940, "Signal loss");
        byte[] distressBytes = mockMvc.perform(post("/api/tourist/alerts/" + incDistress + "/ack-pin")
                        .header("Authorization", touristBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pin\":\"9999\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();

        // SEC-4 / P12: Byte-for-byte identical payload on tourist device!
        assertThat(distressBytes).isEqualTo(safeBytes);

        // Silently upgraded to SILENT_DISTRESS + DISPATCHED for Police
        Incident upgraded = incidents.get(incDistress);
        assertThat(upgraded.getType()).isEqualTo(IncidentType.SILENT_DISTRESS);
        assertThat(upgraded.getSeverity()).isEqualTo("CRITICAL");
        assertThat(upgraded.getStatus()).isEqualTo("DISPATCHED");

        ArgumentCaptor<IncidentAlertDto> stompCaptor = ArgumentCaptor.forClass(IncidentAlertDto.class);
        verify(incidentBroadcaster, atLeastOnce()).broadcast(stompCaptor.capture());
        assertThat(stompCaptor.getAllValues())
                .anyMatch(dto -> "SILENT_DISTRESS".equals(dto.type()) && "CRITICAL".equals(dto.severity()));

        // Tourist's watched phone must NOT show the camouflaged distress incident in GET /api/tourist/alerts
        mockMvc.perform(get("/api/tourist/alerts").header("Authorization", touristBearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void returnsCoercionScriptBannerOnOfficerVerifyAndLocksPinAfterThreeWrongTries() throws Exception {
        UUID incOfficer = incidentService.raise(IncidentType.ROUTE_DEVIATION, TOURIST_ID, null, 25.5788, 91.8933, "Deviation check");

        mockMvc.perform(post("/api/safety/incidents/" + incOfficer + "/verify-pin")
                        .header("Authorization", policeBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pin\":\"9999\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value("DISTRESS"))
                .andExpect(jsonPath("$.coercionScriptWarning").value(
                        "COERCION ALERT — Speak calmly, tell caller 'Thank you, alert closed', hang up normally, and dispatch Police silently."
                ));

        // 3 wrong tries on another incident -> PIN locked + PIN_LOCKOUT_ALERT raised (P14)
        UUID incLock = incidentService.raise(IncidentType.SIGNAL_LOSS, TOURIST_ID, null, 25.5790, 91.8935, "Dead zone");
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/api/safety/incidents/" + incLock + "/verify-pin")
                            .header("Authorization", policeBearer)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"pin\":\"0000\"}"))
                    .andExpect(status().is4xxClientError());
        }
        assertThat(incidents.get(incLock).isPinLocked()).isTrue();
        assertThat(incidents.values()).anyMatch(i -> i.getType() == IncidentType.PIN_LOCKOUT_ALERT);
    }
}
