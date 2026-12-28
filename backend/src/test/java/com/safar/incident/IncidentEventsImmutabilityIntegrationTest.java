package com.safar.incident;

import com.safar.TestPostgisConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import(TestPostgisConfig.class)
@EnabledIf("com.safar.TestPostgisConfig#isPostgresOrDockerAvailable")
class IncidentEventsImmutabilityIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private IncidentServiceImpl incidentService;

    @Test
    void enforcesPostgreSqlAppendOnlyTriggerOnIncidentEvents() {
        UUID touristId = UUID.fromString("22222222-2222-2222-2222-222222222201");
        UUID incId = incidentService.raise(IncidentType.SOS_AMBULANCE, touristId, null, 25.5788, 91.8933, "Trigger proof");

        assertThatThrownBy(() -> jdbcTemplate.update(
                "UPDATE incident_events SET notes = 'tampered' WHERE incident_id = ?", incId
        )).hasMessageContaining("incident_events is append-only");

        assertThatThrownBy(() -> jdbcTemplate.update(
                "DELETE FROM incident_events WHERE incident_id = ?", incId
        )).hasMessageContaining("incident_events is append-only");
    }
}
