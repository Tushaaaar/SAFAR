package com.safar.billing;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "settlements")
public class Settlement {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "booking_id", nullable = false, unique = true)
    private UUID bookingId;

    @Column(name = "org_id", nullable = false)
    private UUID orgId;

    @Column(name = "gross_paise", nullable = false)
    private long grossPaise;

    @Column(name = "safar_commission_paise", nullable = false)
    private long safarCommissionPaise;

    @Column(name = "gst_paise", nullable = false)
    private long gstPaise;

    @Column(name = "tcs_paise", nullable = false)
    private long tcsPaise;

    @Column(name = "operator_net_paise", nullable = false)
    private long operatorNetPaise;

    @Column(name = "status", length = 20, nullable = false)
    private String status = "ESCROW_HELD";

    @Column(name = "hold_incident_id")
    private UUID holdIncidentId;

    @Column(name = "hold_reason", columnDefinition = "TEXT")
    private String holdReason;

    @Column(name = "invoice_no", length = 32, nullable = false, unique = true)
    private String invoiceNo;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "released_at")
    private Instant releasedAt;

    protected Settlement() {
    }

    public Settlement(UUID id,
                      UUID bookingId,
                      UUID orgId,
                      long grossPaise,
                      long safarCommissionPaise,
                      long gstPaise,
                      long tcsPaise,
                      long operatorNetPaise,
                      String status,
                      String invoiceNo) {
        this.id = id;
        this.bookingId = bookingId;
        this.orgId = orgId;
        this.grossPaise = grossPaise;
        this.safarCommissionPaise = safarCommissionPaise;
        this.gstPaise = gstPaise;
        this.tcsPaise = tcsPaise;
        this.operatorNetPaise = operatorNetPaise;
        this.status = status != null ? status : "ESCROW_HELD";
        this.invoiceNo = invoiceNo;
        this.updatedAt = Instant.now();
    }

    @PrePersist
    void prePersist() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        this.updatedAt = Instant.now();
    }

    @PreUpdate
    void preUpdate() {
        this.updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getBookingId() {
        return bookingId;
    }

    public UUID getOrgId() {
        return orgId;
    }

    public long getGrossPaise() {
        return grossPaise;
    }

    public long getSafarCommissionPaise() {
        return safarCommissionPaise;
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

    public UUID getHoldIncidentId() {
        return holdIncidentId;
    }

    public void setHoldIncidentId(UUID holdIncidentId) {
        this.holdIncidentId = holdIncidentId;
    }

    public String getHoldReason() {
        return holdReason;
    }

    public void setHoldReason(String holdReason) {
        this.holdReason = holdReason;
    }

    public String getInvoiceNo() {
        return invoiceNo;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getReleasedAt() {
        return releasedAt;
    }

    public void setReleasedAt(Instant releasedAt) {
        this.releasedAt = releasedAt;
    }
}
