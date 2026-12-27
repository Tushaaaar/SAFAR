package com.safar.operator;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "otp_challenges")
public class OtpChallenge {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "tourist_id", nullable = false)
    private UUID touristId;

    @Column(name = "operator_user_id", nullable = false)
    private UUID operatorUserId;

    @Column(name = "purpose", length = 24, nullable = false)
    private String purpose = "BIKE_RENTAL";

    @Column(name = "code_hash", length = 100, nullable = false)
    private String codeHash;

    @Column(name = "plain_for_tourist_encrypted", nullable = false, columnDefinition = "TEXT")
    private String plainForTouristEncrypted;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "attempts", nullable = false)
    private int attempts;

    @Column(name = "consumed", nullable = false)
    private boolean consumed;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected OtpChallenge() {
    }

    public OtpChallenge(UUID id,
                        UUID touristId,
                        UUID operatorUserId,
                        String purpose,
                        String codeHash,
                        String plainForTouristEncrypted,
                        Instant expiresAt) {
        this.id = id;
        this.touristId = touristId;
        this.operatorUserId = operatorUserId;
        this.purpose = purpose != null ? purpose : "BIKE_RENTAL";
        this.codeHash = codeHash;
        this.plainForTouristEncrypted = plainForTouristEncrypted;
        this.expiresAt = expiresAt;
        this.attempts = 0;
        this.consumed = false;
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

    public UUID getOperatorUserId() {
        return operatorUserId;
    }

    public String getPurpose() {
        return purpose;
    }

    public String getCodeHash() {
        return codeHash;
    }

    public String getPlainForTouristEncrypted() {
        return plainForTouristEncrypted;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public int getAttempts() {
        return attempts;
    }

    public void incrementAttempts() {
        this.attempts++;
    }

    public boolean isConsumed() {
        return consumed;
    }

    public void setConsumed(boolean consumed) {
        this.consumed = consumed;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
