package com.safar.incident;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import org.locationtech.jts.geom.Point;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "incidents")
public class Incident {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "tourist_id", nullable = false)
    private UUID touristId;

    @Column(name = "trip_id")
    private UUID tripId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", length = 24, nullable = false)
    private IncidentType type;

    @Column(name = "severity", length = 12, nullable = false)
    private String severity;

    @Column(name = "status", length = 20, nullable = false)
    private String status = "OPEN";

    @Column(name = "last_point", columnDefinition = "geometry(Point,4326)")
    private Point lastPoint;

    @Column(name = "pin_attempts", nullable = false)
    private int pinAttempts;

    @Column(name = "pin_locked", nullable = false)
    private boolean pinLocked;

    @Column(name = "assigned_unit", length = 64)
    private String assignedUnit;

    @Column(name = "driver_phone", length = 24)
    private String driverPhone;

    @Column(name = "summary_note", columnDefinition = "TEXT")
    private String summaryNote;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    protected Incident() {
    }

    public Incident(UUID id,
                    UUID touristId,
                    UUID tripId,
                    IncidentType type,
                    String severity,
                    String status,
                    Point lastPoint,
                    String driverPhone,
                    String summaryNote) {
        this.id = id;
        this.touristId = touristId;
        this.tripId = tripId;
        this.type = type;
        this.severity = severity;
        this.status = status != null ? status : "OPEN";
        this.lastPoint = lastPoint;
        this.driverPhone = driverPhone;
        this.summaryNote = summaryNote;
        this.createdAt = Instant.now();
    }

    @PrePersist
    void prePersist() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getTouristId() {
        return touristId;
    }

    public UUID getTripId() {
        return tripId;
    }

    public IncidentType getType() {
        return type;
    }

    public void setType(IncidentType type) {
        this.type = type;
    }

    public String getSeverity() {
        return severity;
    }

    public void setSeverity(String severity) {
        this.severity = severity;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Point getLastPoint() {
        return lastPoint;
    }

    public void setLastPoint(Point lastPoint) {
        this.lastPoint = lastPoint;
    }

    public int getPinAttempts() {
        return pinAttempts;
    }

    public void incrementPinAttempts() {
        this.pinAttempts++;
    }

    public boolean isPinLocked() {
        return pinLocked;
    }

    public void setPinLocked(boolean pinLocked) {
        this.pinLocked = pinLocked;
    }

    public String getAssignedUnit() {
        return assignedUnit;
    }

    public void setAssignedUnit(String assignedUnit) {
        this.assignedUnit = assignedUnit;
    }

    public String getDriverPhone() {
        return driverPhone;
    }

    public String getSummaryNote() {
        return summaryNote;
    }

    public void setSummaryNote(String summaryNote) {
        this.summaryNote = summaryNote;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getResolvedAt() {
        return resolvedAt;
    }

    public void setResolvedAt(Instant resolvedAt) {
        this.resolvedAt = resolvedAt;
    }
}
