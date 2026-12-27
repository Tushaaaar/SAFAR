package com.safar.incident;

import com.safar.auth.JwtAuthFilter;
import com.safar.auth.JwtService;
import com.safar.auth.LoginRateLimitFilter;
import com.safar.auth.UserRepository;
import com.safar.auth.UserStatusCache;
import com.safar.common.GlobalExceptionHandler;
import com.safar.config.SecurityConfig;
import com.safar.touristid.TouristProfileRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = DevAlertController.class)
@AutoConfigureMockMvc
@ActiveProfiles("demo")
@Import({
        SecurityConfig.class,
        JwtService.class,
        JwtAuthFilter.class,
        UserStatusCache.class,
        LoginRateLimitFilter.class,
        GlobalExceptionHandler.class
})
class DevAlertControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IncidentBroadcaster incidentBroadcaster;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private TouristProfileRepository touristProfileRepository;

    @Test
    void triggersDevStompAlertInDemoProfile() throws Exception {
        mockMvc.perform(post("/api/dev/test-alert")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"SOS_POLICE\",\"lat\":25.5788,\"lng\":91.8933}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("SOS_POLICE"))
                .andExpect(jsonPath("$.severity").value("CRITICAL"))
                .andExpect(jsonPath("$.touristCode").value("SAFAR-2026-0001"));

        verify(incidentBroadcaster).broadcast(any(IncidentAlertDto.class));
    }
}
