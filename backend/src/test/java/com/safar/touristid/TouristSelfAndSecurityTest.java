package com.safar.touristid;

import com.safar.auth.JwtAuthFilter;
import com.safar.auth.JwtService;
import com.safar.auth.LoginRateLimitFilter;
import com.safar.auth.Role;
import com.safar.auth.StompJwtChannelInterceptor;
import com.safar.auth.User;
import com.safar.auth.UserRepository;
import com.safar.auth.UserStatusCache;
import com.safar.common.GlobalExceptionHandler;
import com.safar.config.SecurityConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = TouristSelfController.class)
@AutoConfigureMockMvc
@Import({
        SecurityConfig.class,
        JwtService.class,
        JwtAuthFilter.class,
        UserStatusCache.class,
        LoginRateLimitFilter.class,
        GlobalExceptionHandler.class,
        QrTokenSigner.class,
        TouristSelfService.class,
        StompJwtChannelInterceptor.class
})
class TouristSelfAndSecurityTest {

    private static final UUID TOURIST_USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111105");
    private static final UUID TOURIST_ID = UUID.fromString("22222222-2222-2222-2222-222222222201");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private UserStatusCache userStatusCache;

    @Autowired
    private StompJwtChannelInterceptor stompInterceptor;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private TouristProfileRepository touristProfileRepository;

    private TouristProfile profile;
    private String touristBearer;

    @BeforeEach
    void setUp() {
        userStatusCache.clearAll();
        User touristUser = new User(TOURIST_USER_ID, "tourist1", "hash", Role.TOURIST, null, true);
        profile = new TouristProfile(
                TOURIST_ID,
                TOURIST_USER_ID,
                "SAFAR-2026-0001",
                "Emily Watson",
                "GB",
                true,
                "PASSPORT",
                "AQIDBAUGBwgJCgsMndXXui2qvuVPA92CWy9RhIiG1dEePC0UJCuHzD8=",
                "48cb23fad261f5edce8a68b01d0baae51eeb8ca2c96893b6a30cfd9415617878",
                null,
                "+44-7700-900123",
                "+44-7700-900999",
                passwordEncoder.encode("1234"),
                passwordEncoder.encode("9999"),
                false,
                null,
                "ACTIVE",
                Instant.ofEpochSecond(1830297599L),
                "8c538b3c114480d9bebc6849211a2a4e5b82dc00045e3dd195828bb9f91d3169",
                "ANCHORED",
                "0xseed"
        );
        when(userRepository.findById(TOURIST_USER_ID)).thenReturn(Optional.of(touristUser));
        when(touristProfileRepository.findByUserId(TOURIST_USER_ID)).thenReturn(Optional.of(profile));
        when(touristProfileRepository.save(any(TouristProfile.class))).thenAnswer(inv -> inv.getArgument(0));
        touristBearer = "Bearer " + jwtService.issueToken(touristUser).token();
    }

    @Test
    void fetchesOwnDigitalIdTogglesConsentAndValidatesDistinctDualPins() throws Exception {
        mockMvc.perform(get("/api/tourist/id").header("Authorization", touristBearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.touristCode").value("SAFAR-2026-0001"))
                .andExpect(jsonPath("$.qrToken").exists())
                .andExpect(jsonPath("$.docNumberEncrypted").doesNotExist())
                .andExpect(jsonPath("$.safePinHash").doesNotExist());

        mockMvc.perform(patch("/api/tourist/consent")
                        .header("Authorization", touristBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"trackingConsent\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trackingConsent").value(true));
        assertThat(profile.getConsentAt()).isNotNull();

        // Identical Safe & Distress PIN must be rejected with 400
        mockMvc.perform(put("/api/tourist/pins")
                        .header("Authorization", touristBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentSafePin\":\"1234\",\"newSafePin\":\"5555\",\"newDistressPin\":\"5555\"}"))
                .andExpect(status().isBadRequest());

        // Distinct valid Safe & Distress PIN update succeeds
        mockMvc.perform(put("/api/tourist/pins")
                        .header("Authorization", touristBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentSafePin\":\"1234\",\"newSafePin\":\"2580\",\"newDistressPin\":\"0852\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updated").value(true));
        assertThat(passwordEncoder.matches("2580", profile.getSafePinHash())).isTrue();
        assertThat(passwordEncoder.matches("0852", profile.getDistressPinHash())).isTrue();
    }

    @Test
    void enforcesJwtOnStompConnectFrames() {
        StompHeaderAccessor missingAuth = StompHeaderAccessor.create(StompCommand.CONNECT);
        missingAuth.setLeaveMutable(true);
        Message<byte[]> unauthMsg = MessageBuilder.createMessage(new byte[0], missingAuth.getMessageHeaders());
        assertThatThrownBy(() -> stompInterceptor.preSend(unauthMsg, null))
                .isInstanceOf(IllegalArgumentException.class);

        StompHeaderAccessor validAuth = StompHeaderAccessor.create(StompCommand.CONNECT);
        validAuth.setNativeHeader("Authorization", touristBearer);
        validAuth.setLeaveMutable(true);
        Message<byte[]> authMsg = MessageBuilder.createMessage(new byte[0], validAuth.getMessageHeaders());
        Message<?> accepted = stompInterceptor.preSend(authMsg, null);
        StompHeaderAccessor acc = MessageHeaderAccessor.getAccessor(accepted, StompHeaderAccessor.class);
        assertThat(acc).isNotNull();
        assertThat(acc.getUser()).isNotNull();
        assertThat(acc.getUser().getName()).isEqualTo("tourist1");
    }
}
