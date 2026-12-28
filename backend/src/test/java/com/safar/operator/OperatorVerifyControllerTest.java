package com.safar.operator;

import com.safar.auth.JwtAuthFilter;
import com.safar.auth.JwtService;
import com.safar.auth.LoginRateLimitFilter;
import com.safar.auth.Role;
import com.safar.auth.User;
import com.safar.auth.UserRepository;
import com.safar.auth.UserStatusCache;
import com.safar.common.GlobalExceptionHandler;
import com.safar.config.SecurityConfig;
import com.safar.touristid.TouristInternalView;
import com.safar.touristid.TouristLookupService;
import com.safar.touristid.TouristProfileRepository;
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
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = OperatorVerifyController.class)
@AutoConfigureMockMvc
@Import({
        SecurityConfig.class,
        JwtService.class,
        JwtAuthFilter.class,
        UserStatusCache.class,
        LoginRateLimitFilter.class,
        GlobalExceptionHandler.class,
        VerifyService.class
})
class OperatorVerifyControllerTest {

    private static final UUID HOTEL_USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111103");
    private static final String SEED_QR = "SAFAR-2026-0001.1830297599.b9LymKZFTWrd_rGtgcQyR4xCwjEKH_tiso5Z5wH4GjM";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UserStatusCache userStatusCache;

    @MockitoBean
    private TouristLookupService touristLookupService;

    @MockitoBean
    private VerificationLogRepository verificationLogRepository;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private TouristProfileRepository touristProfileRepository;

    private String operatorBearer;

    @BeforeEach
    void setUp() {
        userStatusCache.clearAll();
        User hotel = new User(HOTEL_USER_ID, "hotel1", "hash", Role.OPERATOR, "HOTEL", true);
        when(userRepository.findById(HOTEL_USER_ID)).thenReturn(Optional.of(hotel));
        when(verificationLogRepository.save(any(VerificationLog.class))).thenAnswer(inv -> inv.getArgument(0));
        operatorBearer = "Bearer " + jwtService.issueToken(hotel).token();
    }

    @Test
    void verifiesSeedSignedQrAndRejectsTamperedSignatureWithZeroPiiLeakage() throws Exception {
        TouristInternalView seedView = new TouristInternalView(
                UUID.fromString("22222222-2222-2222-2222-222222222201"),
                "SAFAR-2026-0001",
                "Emily Watson",
                "GB",
                true,
                "PASSPORT",
                "48cb23fad261f5edce8a68b01d0baae51eeb8ca2c96893b6a30cfd9415617878",
                "uploads/emily.jpg",
                "+44-7700-900123",
                "+44-7700-900999",
                true,
                "ACTIVE",
                Instant.ofEpochSecond(1830297599L),
                "8c538b3c114480d9bebc6849211a2a4e5b82dc00045e3dd195828bb9f91d3169",
                "ANCHORED",
                "0xseed"
        );
        when(touristLookupService.findByCode("SAFAR-2026-0001")).thenReturn(Optional.of(seedView));

        mockMvc.perform(post("/api/operator/verify")
                        .header("Authorization", operatorBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"qrOrCode\":\"" + SEED_QR + "\",\"actionType\":\"HOTEL_CHECKIN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.reason").value("OK"))
                .andExpect(jsonPath("$.touristCode").value("SAFAR-2026-0001"))
                .andExpect(jsonPath("$.fullName").value("Emily Watson"))
                .andExpect(jsonPath("$.photoUrl").value("/api/files/photos/emily.jpg"))
                .andExpect(jsonPath("$.verificationMethod").value("QR_SIGNED"))
                .andExpect(jsonPath("$.phone").doesNotExist())
                .andExpect(jsonPath("$.docBlindIndex").doesNotExist());

        String tamperedQr = "SAFAR-2026-0001.1830297599.TAMPERED_HMAC_SIGNATURE_1234567890";
        mockMvc.perform(post("/api/operator/verify")
                        .header("Authorization", operatorBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"qrOrCode\":\"" + tamperedQr + "\",\"actionType\":\"HOTEL_CHECKIN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(false))
                .andExpect(jsonPath("$.reason").value("INVALID_SIGNATURE"))
                .andExpect(jsonPath("$.fullName").isEmpty());
    }

    @Test
    void logsManualCodeVerificationAndBlocksLostTourist() throws Exception {
        TouristInternalView lostView = new TouristInternalView(
                UUID.fromString("22222222-2222-2222-2222-222222222201"),
                "SAFAR-2026-0001",
                "Emily Watson",
                "GB",
                true,
                "PASSPORT",
                "48cb23fad261f5edce8a68b01d0baae51eeb8ca2c96893b6a30cfd9415617878",
                null,
                "+44-7700-900123",
                "+44-7700-900999",
                true,
                "LOST",
                Instant.ofEpochSecond(1830297599L),
                "8c538b3c114480d9bebc6849211a2a4e5b82dc00045e3dd195828bb9f91d3169",
                "ANCHORED",
                "0xseed"
        );
        when(touristLookupService.findByCode("SAFAR-2026-0001")).thenReturn(Optional.of(lostView));

        mockMvc.perform(post("/api/operator/verify")
                        .header("Authorization", operatorBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"qrOrCode\":\"SAFAR-2026-0001\",\"actionType\":\"CAB_BOARDING\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(false))
                .andExpect(jsonPath("$.reason").value("ID_LOST"))
                .andExpect(jsonPath("$.verificationMethod").value("MANUAL_CODE"));
    }
}
