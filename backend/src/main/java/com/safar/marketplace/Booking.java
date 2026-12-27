package com.safar.marketplace;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "bookings")
public class Booking {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "booking_code", length = 28, nullable = false, unique = true)
    private String bookingCode;

    @Column(name = "tourist_id", nullable = false)
    private UUID touristId;

    @Column(name = "org_id", nullable = false)
    private UUID orgId;

    @Column(name = "listing_id", nullable = false)
    private UUID listingId;

    @Column(name = "trip_id")
    private UUID tripId;

    @Column(name = "verification_log_id")
    private UUID verificationLogId;

    @Column(name = "units", nullable = false)
    private int units = 1;

    @Column(name = "gross_paise", nullable = false)
    private long grossPaise;

    @Column(name = "commission_bps", nullable = false)
    private int commissionBps;

    @Column(name = "commission_paise", nullable = false)
    private long commissionPaise;

    @Column(name = "gst_paise", nullable = false)
    private long gstPaise;

    @Column(name = "tcs_paise", nullable = false)
    private long tcsPaise;

    @Column(name = "operator_net_paise", nullable = false)
    private long operatorNetPaise;

    @Column(name = "status", length = 20, nullable = false)
    private String status = "PENDING_PAYMENT";

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Booking() {
    }

    public Booking(UUID id,
                   String bookingCode,
                   UUID touristId,
                   UUID orgId,
                   UUID listingId,
                   int units,
                   long grossPaise,
                   int commissionBps,
                   long commissionPaise,
                   long gstPaise,
                   long tcsPaise,
                   long operatorNetPaise,
                   String status) {
        this.id = id;
        this.bookingCode = bookingCode;
        this.touristId = touristId;
        this.orgId = orgId;
        this.listingId = listingId;
        this.units = units;
        this.grossPaise = grossPaise;
        this.commissionBps = commissionBps;
        this.commissionPaise = commissionPaise;
        this.gstPaise = gstPaise;
        this.tcsPaise = tcsPaise;
        this.operatorNetPaise = operatorNetPaise;
        this.status = status != null ? status : "PENDING_PAYMENT";
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PrePersist
    void prePersist() {
        Instant now = Instant.now();
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        this.updatedAt = now;
    }

    @PreUpdate
    void preUpdate() {
        this.updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public String getBookingCode() {
        return bookingCode;
    }

    public UUID getTouristId() {
        return touristId;
    }

    public UUID getOrgId() {
        return orgId;
    }

    public UUID getListingId() {
        return listingId;
    }

    public UUID getTripId() {
        return tripId;
    }

    public void setTripId(UUID tripId) {
        this.tripId = tripId;
    }

    public UUID getVerificationLogId() {
        return verificationLogId;
    }

    public void setVerificationLogId(UUID verificationLogId) {
        this.verificationLogId = verificationLogId;
    }

    public int getUnits() {
        return units;
    }

    public long getGrossPaise() {
        return grossPaise;
    }

    public int getCommissionBps() {
        return commissionBps;
    }

    public long getCommissionPaise() {
        return commissionPaise;
    }

    public long getGstPaise() {
        return gstPaise;
    }

    public long getTcsPaise() {
        return tcsPaise;
    }

    public long getOperatorNetPaise() {
        return operatorNetPaise;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
