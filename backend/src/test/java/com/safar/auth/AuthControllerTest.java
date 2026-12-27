package com.safar.auth;

import com.safar.common.GlobalExceptionHandler;
import com.safar.config.SecurityConfig;
import com.safar.touristid.TouristProfile;
import com.safar.touristid.TouristProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AuthController.class)
@AutoConfigureMockMvc
@Import({
        SecurityConfig.class,
        JwtService.class,
        JwtAuthFilter.class,
        UserStatusCache.class,
        LoginRateLimitFilter.class,
        GlobalExceptionHandler.class,
        AuthControllerTest.RbacProbeController.class
})
class AuthControllerTest {

    private static final UUID BOOTH_ID = UUID.fromString("11111111-1111-1111-1111-111111111101");
    private static final UUID TOURIST_USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111105");
    private static final String BCRYPT_SAFAR_123 = "$2a$10$kbOR4EjaOwvjXg4WuJ5CK.JvdgSF8PQoF4vw3c/OsEt.V0GnAx5z.";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private LoginRateLimitFilter loginRateLimitFilter;

    @Autowired
    private UserStatusCache userStatusCache;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private TouristProfileRepository touristProfileRepository;

    @BeforeEach
    void setUp() {
        loginRateLimitFilter.resetAll();
        userStatusCache.clearAll();
    }

    @Test
    void logsInSeededSafetyUserAndEnforcesRoleIsolation() throws Exception {
        User booth = new User(BOOTH_ID, "booth1", BCRYPT_SAFAR_123, Role.SAFETY, "BOOTH", true);
        when(userRepository.findByUsername("booth1")).thenReturn(Optional.of(booth));
        when(userRepository.findById(BOOTH_ID)).thenReturn(Optional.of(booth));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"booth1\",\"password\":\"Safar@123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("booth1"))
                .andExpect(jsonPath("$.role").value("SAFETY"))
                .andExpect(jsonPath("$.subRole").value("BOOTH"))
                .andExpect(jsonPath("$.token").isNotEmpty());

        String token = jwtService.issueToken(booth).token();

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("booth1"))
                .andExpect(jsonPath("$.role").value("SAFETY"));

        mockMvc.perform(get("/api/safety/probe").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/operator/probe").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/tourist/probe").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void blocksRevokedOrLostTouristImmediatelyAfterCacheEviction() throws Exception {
        User touristUser = new User(TOURIST_USER_ID, "tourist1", passwordEncoder.encode("Safar@123"), Role.TOURIST, null, true);
        TouristProfile lostProfile = new TouristProfile(
                UUID.fromString("22222222-2222-2222-2222-222222222201"),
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
                "$2a$10$z3ChtWUT49qQUYaPuxQqnuUAn4MbczEXKaOQQLUt/jBnPJ3tAcgKO",
                "$2a$10$6BKYvDDoSczLYRe.kVIRCe8b4bF9kBFUX7MIfxg4sGgGKTglPkIlO",
                true,
                Instant.now(),
                "LOST",
                Instant.parse("2027-12-31T23:59:59Z"),
                "8c538b3c114480d9bebc6849211a2a4e5b82dc00045e3dd195828bb9f91d3169",
                "ANCHORED",
                null
        );
        when(userRepository.findById(TOURIST_USER_ID)).thenReturn(Optional.of(touristUser));
        when(touristProfileRepository.findByUserId(TOURIST_USER_ID)).thenReturn(Optional.of(lostProfile));

        String token = jwtService.issueToken(touristUser).token();
        userStatusCache.evict(TOURIST_USER_ID);

        mockMvc.perform(get("/api/tourist/probe").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void enforcesProxySafeRateLimitingAgainstSpoofedXForwardedFor() throws Exception {
        when(userRepository.findByUsername("unknown")).thenReturn(Optional.empty());

        for (int i = 1; i <= 10; i++) {
            final int attempt = i;
            mockMvc.perform(post("/api/auth/login")
                            .with(req -> {
                                req.setRemoteAddr("203.0.113.50");
                                return req;
                            })
                            .header("X-Forwarded-For", "198.51.100." + attempt)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\":\"unknown\",\"password\":\"wrong\"}"))
                    .andExpect(status().isUnauthorized());
        }

        mockMvc.perform(post("/api/auth/login")
                        .with(req -> {
                            req.setRemoteAddr("203.0.113.50");
                            return req;
                        })
                        .header("X-Forwarded-For", "198.51.100.99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"unknown\",\"password\":\"wrong\"}"))
                .andExpect(status().isTooManyRequests());
    }

    @TestConfiguration
    @RestController
    static class RbacProbeController {
        @GetMapping("/api/safety/probe")
        Map<String, Boolean> safetyProbe() {
            return Map.of("ok", true);
        }

        @GetMapping("/api/operator/probe")
        Map<String, Boolean> operatorProbe() {
            return Map.of("ok", true);
        }

        @GetMapping("/api/tourist/probe")
        Map<String, Boolean> touristProbe() {
            return Map.of("ok", true);
        }
    }
}
