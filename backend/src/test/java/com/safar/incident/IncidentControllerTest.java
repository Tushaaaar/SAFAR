package com.safar.incident;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataAccessException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class IncidentControllerTest {

    private static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoSpyBean
    private IncidentBroadcaster incidentBroadcaster;

    @Test
    void unauthenticatedRequestsAreRejectedWith401() throws Exception {
        mockMvc.perform(get("/api/safety/incidents"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/dev/test-alert"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "hotel1", roles = "OPERATOR")
    void nonSafetyRoleIsRejectedWith403() throws Exception {
        mockMvc.perform(get("/api/safety/incidents"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "booth1", roles = "SAFETY")
    void fullIncidentLifecycleRecordsAppendOnlyEventsAndBroadcasts() throws Exception {
        String uniqueTitle = "SOS Signal — " + UUID.randomUUID();
        String payload = """
                {
                  "incidentType": "SOS",
                  "title": "%s",
                  "description": "Tourist triggered SOS near Ward's Lake",
                  "latitude": 25.5762,
                  "longitude": 91.8865,
                  "severity": "CRITICAL",
                  "location": "Ward's Lake, Shillong"
                }
                """.formatted(uniqueTitle);

        MvcResult createResult = mockMvc.perform(post("/api/safety/incidents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.severity").value("CRITICAL"))
                .andExpect(jsonPath("$.reportedBy").value("booth1"))
                .andReturn();

        JsonNode createdJson = JSON_MAPPER.readTree(createResult.getResponse().getContentAsString());
        String incidentId = createdJson.get("id").asText();

        // Duplicate open incident should be rejected with 409 CONFLICT
        mockMvc.perform(post("/api/safety/incidents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_OPEN_INCIDENT"));

        // Acknowledge incident
        mockMvc.perform(post("/api/safety/incidents/" + incidentId + "/acknowledge")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"note\":\"Dispatching patrol unit\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACKNOWLEDGED"));

        // Resolve incident
        mockMvc.perform(post("/api/safety/incidents/" + incidentId + "/resolve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"note\":\"Tourist assisted safely\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"))
                .andExpect(jsonPath("$.resolvedAt").isNotEmpty());

        // Verify immutable audit events timeline
        mockMvc.perform(get("/api/safety/incidents/" + incidentId + "/events"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].eventType").value("CREATED"))
                .andExpect(jsonPath("$[1].eventType").value("ACKNOWLEDGED"))
                .andExpect(jsonPath("$[2].eventType").value("RESOLVED"));

        // Verify STOMP broadcasts were triggered
        verify(incidentBroadcaster, atLeastOnce()).broadcastIncident(any(IncidentBroadcastMessage.class));
        verify(incidentBroadcaster, atLeastOnce()).broadcastAlert(any(IncidentBroadcastMessage.class));

        // Verify PostgreSQL append-only trigger blocks UPDATE and DELETE on incident_events
        UUID id = UUID.fromString(incidentId);
        assertThatThrownBy(() ->
                jdbcTemplate.update("UPDATE incident_events SET event_type = 'TAMPER' WHERE incident_id = ?", id))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("incident_events is append-only");

        assertThatThrownBy(() ->
                jdbcTemplate.update("DELETE FROM incident_events WHERE incident_id = ?", id))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("incident_events is append-only");
    }

    @Test
    @WithMockUser(username = "booth1", roles = "SAFETY")
    void devTestAlertCreatesIncidentAndBroadcasts() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/dev/test-alert"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BROADCAST_SENT"))
                .andExpect(jsonPath("$.incident.incidentType").value("TEST_ALERT"))
                .andExpect(jsonPath("$.topics[0]").value("/topic/incidents"))
                .andExpect(jsonPath("$.topics[1]").value("/topic/alerts"))
                .andReturn();

        JsonNode body = JSON_MAPPER.readTree(result.getResponse().getContentAsString());
        assertThat(body.get("incident").get("id").asText()).isNotBlank();

        verify(incidentBroadcaster, atLeastOnce()).broadcastIncident(any(IncidentBroadcastMessage.class));
        verify(incidentBroadcaster, atLeastOnce()).broadcastAlert(any(IncidentBroadcastMessage.class));
    }
}
