package com.safar.billing;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "commission_rules")
public class CommissionRule {

    @Id
    @Column(name = "category", length = 20, nullable = false, updatable = false)
    private String category;

    @Column(name = "rate_bps", nullable = false)
    private int rateBps;

    @Column(name = "gst_on_comm_bps", nullable = false)
    private int gstOnCommBps = 1800;

    @Column(name = "ecom_tcs_bps", nullable = false)
    private int ecomTcsBps = 50;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected CommissionRule() {
    }

    public CommissionRule(String category, int rateBps, int gstOnCommBps, int ecomTcsBps) {
        this.category = category;
        this.rateBps = rateBps;
        this.gstOnCommBps = gstOnCommBps;
        this.ecomTcsBps = ecomTcsBps;
        this.updatedAt = Instant.now();
    }

    @PrePersist
    @PreUpdate
    void touch() {
        this.updatedAt = Instant.now();
    }

    public String getCategory() {
        return category;
    }

    public int getRateBps() {
        return rateBps;
    }

    public int getGstOnCommBps() {
        return gstOnCommBps;
    }

    public int getEcomTcsBps() {
        return ecomTcsBps;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
