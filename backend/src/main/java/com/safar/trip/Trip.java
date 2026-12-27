package com.safar.trip;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import org.locationtech.jts.geom.LineString;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "trips")
public class Trip {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "tourist_id", nullable = false)
    private UUID touristId;

    @Column(name = "operator_user_id", nullable = false)
    private UUID operatorUserId;

    @Column(name = "booking_id")
    private UUID bookingId;

    @Column(name = "driver_name", length = 100)
    private String driverName;

    @Column(name = "driver_phone", length = 24, nullable = false)
    private String driverPhone;

    @Column(name = "vehicle_no", length = 24, nullable = false)
    private String vehicleNo;

    @Column(name = "assigned_route", nullable = false, columnDefinition = "geometry(LineString,4326)")
    private LineString assignedRoute;

    @Column(name = "status", length = 16, nullable = false)
    private String status = "ACTIVE";

    @Column(name = "started_at", nullable = false, updatable = false)
    private Instant startedAt;

    @Column(name = "ended_at")
    private Instant endedAt;

    @Column(name = "last_ping_at")
    private Instant lastPingAt;

    @Column(name = "off_route_since")
    private Instant offRouteSince;

    protected Trip() {
    }

    public Trip(UUID id,
                UUID touristId,
                UUID operatorUserId,
                UUID bookingId,
                String driverName,
                String driverPhone,
                String vehicleNo,
                LineString assignedRoute) {
        this.id = id;
        this.touristId = touristId;
        this.operatorUserId = operatorUserId;
        this.bookingId = bookingId;
        this.driverName = driverName;
        this.driverPhone = driverPhone;
        this.vehicleNo = vehicleNo;
        this.assignedRoute = assignedRoute;
        this.status = "ACTIVE";
        this.startedAt = Instant.now();
    }

    @PrePersist
    void prePersist() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        if (this.startedAt == null) {
            this.startedAt = Instant.now();
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getTouristId() {
        return touristId;
    }

    public UUID getOperatorUserId() {
        return operatorUserId;
    }

    public UUID getBookingId() {
        return bookingId;
    }

    public String getDriverName() {
        return driverName;
    }

    public String getDriverPhone() {
        return driverPhone;
    }

    public String getVehicleNo() {
        return vehicleNo;
    }

    public LineString getAssignedRoute() {
        return assignedRoute;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getEndedAt() {
        return endedAt;
    }

    public void setEndedAt(Instant endedAt) {
        this.endedAt = endedAt;
    }

    public Instant getLastPingAt() {
        return lastPingAt;
    }

    public void setLastPingAt(Instant lastPingAt) {
        this.lastPingAt = lastPingAt;
    }

    public Instant getOffRouteSince() {
        return offRouteSince;
    }

    public void setOffRouteSince(Instant offRouteSince) {
        this.offRouteSince = offRouteSince;
    }
}
