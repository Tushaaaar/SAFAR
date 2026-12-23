package com.safar.trip.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.safar.trip.service.LocationService;
import com.safar.trip.service.TrackingConsentDeniedException;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
class LocationControllerValidationTest {

    @Mock
    private LocationService locationService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new LocationController(locationService)).build();
    }

    @Test
    void acceptsValidSinglePing() throws Exception {
        when(locationService.ingest(any())).thenReturn(new LocationService.IngestResult(1, 1, 0));
        String body = """
            {"pings":[{"clientPingId":"%s","tripId":null,"lat":25.5788,"lng":91.8933,"accuracyM":10.5,"speedMps":5.2,"recordedAt":"2026-12-23T10:00:00Z"}]}
            """.formatted(UUID.randomUUID());

        mockMvc.perform(post("/api/tourist/locations")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isAccepted())
            .andExpect(jsonPath("$.received").value(1))
            .andExpect(jsonPath("$.saved").value(1))
            .andExpect(jsonPath("$.duplicates").value(0));
    }

    @Test
    void rejectsInvalidLatitude() throws Exception {
        String body = """
            {"pings":[{"clientPingId":"%s","lat":95.0,"lng":91.8933,"recordedAt":"2026-12-23T10:00:00Z"}]}
            """.formatted(UUID.randomUUID());

        mockMvc.perform(post("/api/tourist/locations")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
    }

    @Test
    void rejectsInvalidLongitude() throws Exception {
        String body = """
            {"pings":[{"clientPingId":"%s","lat":25.5,"lng":-185.0,"recordedAt":"2026-12-23T10:00:00Z"}]}
            """.formatted(UUID.randomUUID());

        mockMvc.perform(post("/api/tourist/locations")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
    }

    @Test
    void rejectsMissingClientPingId() throws Exception {
        String body = """
            {"pings":[{"lat":25.5,"lng":91.8,"recordedAt":"2026-12-23T10:00:00Z"}]}
            """;

        mockMvc.perform(post("/api/tourist/locations")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
    }

    @Test
    void rejectsInvalidTimestamp() throws Exception {
        String body = """
            {"pings":[{"clientPingId":"%s","lat":25.5,"lng":91.8,"recordedAt":"not-a-timestamp"}]}
            """.formatted(UUID.randomUUID());

        mockMvc.perform(post("/api/tourist/locations")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("MALFORMED_REQUEST"));
    }

    @Test
    void rejectsMoreThanFiftyPings() throws Exception {
        StringBuilder pings = new StringBuilder();
        for (int i = 0; i < 51; i++) {
            if (i > 0) pings.append(",");
            pings.append("""
                {"clientPingId":"%s","lat":25.5,"lng":91.8,"recordedAt":"2026-12-23T10:00:00Z"}
                """.formatted(UUID.randomUUID()));
        }
        String body = "{\"pings\":[" + pings + "]}";

        mockMvc.perform(post("/api/tourist/locations")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
    }

    @Test
    void returnsForbiddenWhenTrackingConsentDenied() throws Exception {
        when(locationService.ingest(any()))
            .thenThrow(new TrackingConsentDeniedException("Tracking consent is disabled"));
        String body = """
            {"pings":[{"clientPingId":"%s","lat":25.5788,"lng":91.8933,"recordedAt":"2026-12-23T10:00:00Z"}]}
            """.formatted(UUID.randomUUID());

        mockMvc.perform(post("/api/tourist/locations")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.error").value("TRACKING_CONSENT_DENIED"));
    }
}
