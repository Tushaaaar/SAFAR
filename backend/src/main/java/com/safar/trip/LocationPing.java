package com.safar.trip;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import org.locationtech.jts.geom.Point;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "location_pings")
public class LocationPing {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "client_ping_id", nullable = false, unique = true)
    private UUID clientPingId;

    @Column(name = "trip_id")
    private UUID tripId;

    @Column(name = "tourist_id", nullable = false)
    private UUID touristId;

    @Column(name = "point", nullable = false, columnDefinition = "geometry(Point,4326)")
    private Point point;

    @Column(name = "accuracy_m")
    private Float accuracyM;

    @Column(name = "speed_mps")
    private Float speedMps;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    @Column(name = "received_at", nullable = false, updatable = false)
    private Instant receivedAt;

    protected LocationPing() {
    }

    public LocationPing(UUID clientPingId,
                        UUID tripId,
                        UUID touristId,
                        Point point,
                        Float accuracyM,
                        Float speedMps,
                        Instant recordedAt) {
        this.clientPingId = clientPingId;
        this.tripId = tripId;
        this.touristId = touristId;
        this.point = point;
        this.accuracyM = accuracyM;
        this.speedMps = speedMps;
        this.recordedAt = recordedAt;
        this.receivedAt = Instant.now();
    }

    @PrePersist
    void prePersist() {
        if (this.receivedAt == null) {
            this.receivedAt = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public UUID getClientPingId() {
        return clientPingId;
    }

    public UUID getTripId() {
        return tripId;
    }

    public UUID getTouristId() {
        return touristId;
    }

    public Point getPoint() {
        return point;
    }

    public Float getAccuracyM() {
        return accuracyM;
    }

    public Float getSpeedMps() {
        return speedMps;
    }

    public Instant getRecordedAt() {
        return recordedAt;
    }

    public Instant getReceivedAt() {
        return receivedAt;
    }
}
