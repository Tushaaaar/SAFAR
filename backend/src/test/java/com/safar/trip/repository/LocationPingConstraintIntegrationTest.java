package com.safar.trip.repository;

import static org.junit.jupiter.api.Assertions.*;

import com.safar.trip.entity.LocationPing;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

@Tag("integration")
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class LocationPingConstraintIntegrationTest {

    @Autowired
    private LocationPingRepository repository;

    private final GeometryFactory geometryFactory = new GeometryFactory(new PrecisionModel(), 4326);

    @Test
    void databaseEnforcesUniqueClientPingId() {
        UUID clientPingId = UUID.randomUUID();
        Point point = geometryFactory.createPoint(new Coordinate(91.8933, 25.5788));
        point.setSRID(4326);

        repository.saveAndFlush(new LocationPing(
            clientPingId, null, Instant.parse("2026-12-23T10:00:00Z"), 10.0, 2.0, point));

        assertThrows(DataIntegrityViolationException.class, () ->
            repository.saveAndFlush(new LocationPing(
                clientPingId, null, Instant.parse("2026-12-23T10:00:15Z"), 10.0, 2.0, point)));
    }
}
