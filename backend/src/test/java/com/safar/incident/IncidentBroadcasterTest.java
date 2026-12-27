package com.safar.incident;

import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.core.io.ClassPathResource;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class IncidentBroadcasterTest {

    @Test
    void broadcastsPureRecordDtoWithoutJtsGeometryLeakageAndVerifiesAppendOnlySqlTrigger() throws Exception {
        SimpMessagingTemplate template = mock(SimpMessagingTemplate.class);
        IncidentBroadcaster broadcaster = new IncidentBroadcaster(template);

        GeometryFactory gf = new GeometryFactory(new PrecisionModel(), 4326);
        Point point = gf.createPoint(new Coordinate(91.8933, 25.5788));
        Incident entity = new Incident(
                UUID.randomUUID(),
                UUID.fromString("22222222-2222-2222-2222-222222222201"),
                null,
                IncidentType.SOS_POLICE,
                "CRITICAL",
                "OPEN",
                point,
                "+91-98630-11223",
                "Police SOS triggered at Ward's Lake"
        );

        IncidentAlertDto dto = IncidentAlertDto.fromEntity(entity, "SAFAR-2026-0001", "Emily Watson");
        broadcaster.broadcast(dto);

        verify(template).convertAndSend(IncidentBroadcaster.ALERTS_TOPIC, dto);
        assertThat(dto.lat()).isEqualTo(25.5788);
        assertThat(dto.lng()).isEqualTo(91.8933);

        JsonMapper mapper = JsonMapper.builder().build();
        String json = mapper.writeValueAsString(dto);
        assertThat(json).contains("\"lat\":25.5788", "\"lng\":91.8933");
        assertThat(json).doesNotContain("envelope", "coordinateSequence", "geometryFactory");

        String v40Sql = new ClassPathResource("db/migration/V40__incident.sql")
                .getContentAsString(StandardCharsets.UTF_8);
        assertThat(v40Sql).contains("uq_open_incident");
        assertThat(v40Sql).contains("BEFORE UPDATE OR DELETE ON incident_events");
        assertThat(v40Sql).contains("incident_events is append-only");
    }
}
