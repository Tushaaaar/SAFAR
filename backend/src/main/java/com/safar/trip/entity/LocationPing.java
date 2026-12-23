package com.safar.trip.entity;

import jakarta.persistence.*;
import org.locationtech.jts.geom.Point;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
    name = "location_pings",
    uniqueConstraints = @UniqueConstraint(name = "uk_location_ping_client_id", columnNames = "client_ping_id")
)
public class LocationPing {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "client_ping_id", nullable = false, unique = true)
    private UUID clientPingId;

    @Column(name = "trip_id")
    private UUID tripId;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    @Column(name = "accuracy_m")
    private Double accuracyM;

    @Column(name = "speed_mps")
    private Double speedMps;

    @Column(name = "location", columnDefinition = "geometry(Point,4326)", nullable = false)
    private Point location;

    protected LocationPing() {}

    public LocationPing(UUID clientPingId, UUID tripId, Instant recordedAt,
                        Double accuracyM, Double speedMps, Point location) {
        this.clientPingId = clientPingId;
        this.tripId = tripId;
        this.recordedAt = recordedAt;
        this.accuracyM = accuracyM;
        this.speedMps = speedMps;
        this.location = location;
    }

    public Long getId() { return id; }
    public UUID getClientPingId() { return clientPingId; }
    public UUID getTripId() { return tripId; }
    public Instant getRecordedAt() { return recordedAt; }
    public Double getAccuracyM() { return accuracyM; }
    public Double getSpeedMps() { return speedMps; }
    public Point getLocation() { return location; }
}
