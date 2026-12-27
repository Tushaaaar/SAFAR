package com.safar.marketplace;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "operator_orgs")
public class OperatorOrg {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "owner_user_id", nullable = false, unique = true)
    private UUID ownerUserId;

    @Column(name = "org_name", length = 120, nullable = false)
    private String orgName;

    @Column(name = "category", length = 20, nullable = false)
    private String category;

    @Column(name = "city", length = 64, nullable = false)
    private String city = "Shillong";

    @Column(name = "gstin", length = 20)
    private String gstin;

    @Column(name = "razorpay_linked_account_id", length = 40)
    private String razorpayLinkedAccountId;

    @Column(name = "verified_badge", nullable = false)
    private boolean verifiedBadge = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected OperatorOrg() {
    }

    public OperatorOrg(UUID id, UUID ownerUserId, String orgName, String category, String city, String gstin, String razorpayLinkedAccountId) {
        this.id = id;
        this.ownerUserId = ownerUserId;
        this.orgName = orgName;
        this.category = category;
        this.city = city != null ? city : "Shillong";
        this.gstin = gstin;
        this.razorpayLinkedAccountId = razorpayLinkedAccountId;
        this.verifiedBadge = true;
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

    public UUID getOwnerUserId() {
        return ownerUserId;
    }

    public String getOrgName() {
        return orgName;
    }

    public String getCategory() {
        return category;
    }

    public String getCity() {
        return city;
    }

    public String getGstin() {
        return gstin;
    }

    public String getRazorpayLinkedAccountId() {
        return razorpayLinkedAccountId;
    }

    public boolean isVerifiedBadge() {
        return verifiedBadge;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
