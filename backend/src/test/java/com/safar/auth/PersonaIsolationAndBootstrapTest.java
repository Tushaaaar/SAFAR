package com.safar.auth;

import com.safar.billing.RevenueController;
import com.safar.billing.RevenueService;
import com.safar.common.GlobalExceptionHandler;
import com.safar.common.WorkspaceBootstrapController;
import com.safar.common.WorkspaceBootstrapService;
import com.safar.config.SecurityConfig;
import com.safar.incident.IncidentTriggerService;
import com.safar.marketplace.BookingQueryService;
import com.safar.marketplace.OperatorOrgSummaryView;
import com.safar.operator.Form3Controller;
import com.safar.operator.Form3Service;
import com.safar.operator.OperatorOtpController;
import com.safar.operator.OtpService;
import com.safar.touristid.BoothController;
import com.safar.touristid.BoothTouristService;
import com.safar.touristid.ChainOutboxWorker;
import com.safar.touristid.TouristInternalView;
import com.safar.touristid.TouristLookupService;
import com.safar.touristid.TouristProfileRepository;
import com.safar.trip.OperatorTripController;
import com.safar.trip.TripService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {
        WorkspaceBootstrapController.class,
        BoothController.class,
        RevenueController.class,
        Form3Controller.class,
        OperatorTripController.class,
        OperatorOtpController.class
})
@AutoConfigureMockMvc
@Import({
        SecurityConfig.class,
        JwtService.class,
        JwtAuthFilter.class,
        UserStatusCache.class,
        LoginRateLimitFilter.class,
        GlobalExceptionHandler.class,
        WorkspaceBootstrapService.class
})
class PersonaIsolationAndBootstrapTest {

    private static final UUID BOOTH_ID = UUID.fromString("11111111-1111-1111-1111-111111111101");
    private static final UUID POLICE_ID = UUID.fromString("11111111-1111-1111-1111-111111111102");
    private static final UUID HOTEL_ID = UUID.fromString("11111111-1111-1111-1111-111111111103");
    private static final UUID CAB_ID = UUID.fromString("11111111-1111-1111-1111-111111111104");
    private static final UUID TOURIST_ID = UUID.fromString("11111111-1111-1111-1111-111111111105");
    private static final UUID BIKE_ID = UUID.fromString("11111111-1111-1111-1111-111111111106");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UserStatusCache userStatusCache;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private TouristProfileRepository touristProfileRepository;

    @MockitoBean
    private TouristLookupService touristLookupService;

    @MockitoBean
    private BookingQueryService bookingQueryService;

    @MockitoBean
    private IncidentTriggerService incidentTriggerService;

    @MockitoBean
    private BoothTouristService boothTouristService;

    @MockitoBean
    private ChainOutboxWorker chainOutboxWorker;

    @MockitoBean
    private RevenueService revenueService;

    @MockitoBean
    private Form3Service form3Service;

    @MockitoBean
    private TripService tripService;

    @MockitoBean
    private OtpService otpService;

    private final Map<UUID, User> users = new ConcurrentHashMap<>();

    @BeforeEach
    void setUp() {
        users.clear();
        userStatusCache.clearAll();

        register(new User(BOOTH_ID, "booth1", "h", Role.SAFETY, "BOOTH", true));
        register(new User(POLICE_ID, "police1", "h", Role.SAFETY, "POLICE", true));
        register(new User(HOTEL_ID, "hotel1", "h", Role.OPERATOR, "HOTEL", true));
        register(new User(CAB_ID, "cab1", "h", Role.OPERATOR, "CAB", true));
        register(new User(TOURIST_ID, "tourist1", "h", Role.TOURIST, null, true));
        register(new User(BIKE_ID, "bike1", "h", Role.OPERATOR, "BIKE", true));

        when(userRepository.findById(any(UUID.class))).thenAnswer(i -> Optional.ofNullable(users.get(i.getArgument(0))));

        when(touristLookupService.findById(TOURIST_ID)).thenReturn(Optional.of(new TouristInternalView(
                UUID.fromString("22222222-2222-2222-2222-222222222201"),
                "SAFAR-2026-0001", "Emily Watson", "GB", true, "PASSPORT",
                "48cb", null, "+44", "+44", true, "ACTIVE",
                Instant.parse("2027-12-31T23:59:59Z"), "8c53", "ANCHORED", "0x1"
        )));
        when(touristLookupService.countSummaryStats()).thenReturn(Map.of(
                "totalIssued", 12L, "activePasses", 11L, "pendingChainAnchors", 1L
        ));
        when(bookingQueryService.findOrgSummaryByOwnerUserId(HOTEL_ID)).thenReturn(Optional.of(
                new OperatorOrgSummaryView(UUID.randomUUID(), "Pinewood Heritage Homestay", "HOTEL", "Shillong", "17AABCP1234H1Z5", true)
        ));
        when(bookingQueryService.findOrgSummaryByOwnerUserId(CAB_ID)).thenReturn(Optional.of(
                new OperatorOrgSummaryView(UUID.randomUUID(), "Khasi Hills Safe Cabs", "CAB", "Shillong", "17AABCK5678C1Z2", true)
        ));
        when(bookingQueryService.findOrgSummaryByOwnerUserId(BIKE_ID)).thenReturn(Optional.of(
                new OperatorOrgSummaryView(UUID.randomUUID(), "Shillong Himalayan Bike Rentals", "BIKE", "Shillong", "17AABCS9012B1Z9", true)
        ));
        when(incidentTriggerService.findOpenIncidentTypes(any())).thenReturn(Set.of());
    }

    private void register(User u) {
        users.put(u.getId(), u);
    }

    private String bearer(UUID id) {
        return "Bearer " + jwtService.issueToken(users.get(id)).token();
    }

    @Test
    void returnsDistinctIsolatedBootstrapPayloadsForAllSixPersonas() throws Exception {
        mockMvc.perform(get("/api/workspace/bootstrap").header("Authorization", bearer(TOURIST_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.persona").value("TOURIST"))
                .andExpect(jsonPath("$.theme").value("TOURIST"))
                .andExpect(jsonPath("$.homeRoute").value("/tourist/explore"))
                .andExpect(jsonPath("$.organization").isEmpty())
                .andExpect(jsonPath("$.metrics.touristCode").value("SAFAR-2026-0001"));

        mockMvc.perform(get("/api/workspace/bootstrap").header("Authorization", bearer(BOOTH_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.persona").value("BOOTH"))
                .andExpect(jsonPath("$.theme").value("BOOTH"))
                .andExpect(jsonPath("$.homeRoute").value("/safety/booth"))
                .andExpect(jsonPath("$.allowedRoutes.length()").value(1))
                .andExpect(jsonPath("$.metrics.totalIssued").value(12));

        mockMvc.perform(get("/api/workspace/bootstrap").header("Authorization", bearer(POLICE_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.persona").value("POLICE"))
                .andExpect(jsonPath("$.theme").value("POLICE"))
                .andExpect(jsonPath("$.homeRoute").value("/safety/map"))
                .andExpect(jsonPath("$.allowedRoutes.length()").value(4));

        mockMvc.perform(get("/api/workspace/bootstrap").header("Authorization", bearer(CAB_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.persona").value("CAB"))
                .andExpect(jsonPath("$.homeRoute").value("/operator/trips"))
                .andExpect(jsonPath("$.defaultVerifyAction").value("CAB_BOARDING"))
                .andExpect(jsonPath("$.organization.orgName").value("Khasi Hills Safe Cabs"));

        mockMvc.perform(get("/api/workspace/bootstrap").header("Authorization", bearer(HOTEL_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.persona").value("HOTEL"))
                .andExpect(jsonPath("$.homeRoute").value("/operator/verify"))
                .andExpect(jsonPath("$.defaultVerifyAction").value("HOTEL_CHECKIN"))
                .andExpect(jsonPath("$.organization.orgName").value("Pinewood Heritage Homestay"));

        mockMvc.perform(get("/api/workspace/bootstrap").header("Authorization", bearer(BIKE_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.persona").value("BIKE"))
                .andExpect(jsonPath("$.homeRoute").value("/operator/verify"))
                .andExpect(jsonPath("$.defaultVerifyAction").value("BIKE_RENTAL"))
                .andExpect(jsonPath("$.organization.orgName").value("Shillong Himalayan Bike Rentals"));
    }

    @Test
    void enforcesStrict403SubRoleBoundariesAcrossSafetyAndOperatorEndpoints() throws Exception {
        // Booth officer cannot read Police revenue ledger (403)
        mockMvc.perform(get("/api/safety/revenue/summary").header("Authorization", bearer(BOOTH_ID)))
                .andExpect(status().isForbidden());

        // Police officer cannot issue Booth KYC IDs (403), though Police CAN read GET /api/safety/booth/tourists for audit
        mockMvc.perform(post("/api/safety/booth/tourists")
                        .header("Authorization", bearer(POLICE_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/safety/booth/tourists").header("Authorization", bearer(POLICE_ID)))
                .andExpect(status().isOk());

        // Hotel operator cannot access Cab corridor trips or Bike OTP challenges (403)
        mockMvc.perform(get("/api/operator/trips").header("Authorization", bearer(HOTEL_ID)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/operator/otp/request")
                        .header("Authorization", bearer(HOTEL_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"touristCode\":\"SAFAR-2026-0001\"}"))
                .andExpect(status().isForbidden());

        // Cab operator cannot generate Hotel FRRO Form III (403)
        mockMvc.perform(get("/api/operator/form3/SAFAR-2026-0001").header("Authorization", bearer(CAB_ID)))
                .andExpect(status().isForbidden());

        // Bike operator cannot access Cab corridor trips or Hotel Form III (403)
        mockMvc.perform(get("/api/operator/trips").header("Authorization", bearer(BIKE_ID)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/operator/form3/SAFAR-2026-0001").header("Authorization", bearer(BIKE_ID)))
                .andExpect(status().isForbidden());
    }
}
