package com.safar.trip;

import com.safar.auth.JwtAuthFilter;
import com.safar.auth.JwtService;
import com.safar.auth.LoginRateLimitFilter;
import com.safar.auth.Role;
import com.safar.auth.User;
import com.safar.auth.UserRepository;
import com.safar.auth.UserStatusCache;
import com.safar.common.GlobalExceptionHandler;
import com.safar.config.SecurityConfig;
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

@WebMvcTest(controllers = LocationController.class)
@AutoConfigureMockMvc
@Import({
        SecurityConfig.class,
        JwtService.class,
        JwtAuthFilter.class,
        UserStatusCache.class,
        LoginRateLimitFilter.class,
        GlobalExceptionHandler.class
})
class LocationControllerTest {

    private static final UUID TOURIST_USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111105");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UserStatusCache userStatusCache;

    @MockitoBean
    private LocationIngestionService locationIngestionService;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private TouristProfileRepository touristProfileRepository;

    private String touristBearer;

    @BeforeEach
    void setUp() {
        userStatusCache.clearAll();
        User tourist = new User(TOURIST_USER_ID, "tourist1", "hash", Role.TOURIST, null, true);
        when(userRepository.findById(TOURIST_USER_ID)).thenReturn(Optional.of(tourist));
        when(touristProfileRepository.findByUserId(TOURIST_USER_ID)).thenReturn(Optional.empty());
        touristBearer = "Bearer " + jwtService.issueToken(tourist).token();
    }

    @Test
    void acceptsValidLocationBatchForTouristRoleAndRejectsOutOfRangeLatitude() throws Exception {
        when(locationIngestionService.ingestBatch(any(), any()))
                .thenReturn(new LocationIngestResponse(1, 1, 0, Instant.parse("2026-12-27T08:00:00Z")));

        String validBody = """
                {
                  "touristCode": "SAFAR-2026-0001",
                  "pings": [
                    {
                      "clientPingId": "88888888-8888-8888-8888-888888888801",
                      "lat": 25.5788,
                      "lng": 91.8933,
                      "accuracyM": 9.5,
                      "speedMps": 8.0,
                      "recordedAt": "2026-12-27T08:00:00Z"
                    }
                  ]
                }
                """;

        mockMvc.perform(post("/api/tourist/locations")
                        .header("Authorization", touristBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accepted").value(1))
                .andExpect(jsonPath("$.duplicatesIgnored").value(0));

        String invalidLatBody = """
                {
                  "pings": [
                    {
                      "clientPingId": "88888888-8888-8888-8888-888888888802",
                      "lat": 125.0,
                      "lng": 91.8933,
                      "recordedAt": "2026-12-27T08:00:00Z"
                    }
                  ]
                }
                """;

        mockMvc.perform(post("/api/tourist/locations")
                        .header("Authorization", touristBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidLatBody))
                .andExpect(status().isBadRequest());
    }
}
