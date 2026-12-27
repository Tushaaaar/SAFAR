package com.safar.operator;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "verification_logs")
public class VerificationLog {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "tourist_id")
    private UUID touristId;

    @Column(name = "scanned_code", length = 32)
    private String scannedCode;

    @Column(name = "operator_user_id", nullable = false)
    private UUID operatorUserId;

    @Column(name = "action_type", length = 24, nullable = false)
    private String actionType;

    @Column(name = "verification_method", length = 16, nullable = false)
    private String verificationMethod;

    @Column(name = "result_valid", nullable = false)
    private boolean resultValid;

    @Column(name = "failure_reason", length = 32)
    private String failureReason;

    @Column(name = "otp_verified", nullable = false)
    private boolean otpVerified;

    @Column(name = "verified_at", nullable = false, updatable = false)
    private Instant verifiedAt;

    protected VerificationLog() {
    }

    public VerificationLog(UUID id,
                           UUID touristId,
                           String scannedCode,
                           UUID operatorUserId,
                           String actionType,
                           String verificationMethod,
                           boolean resultValid,
                           String failureReason,
                           boolean otpVerified) {
        this.id = id;
        this.touristId = touristId;
        this.scannedCode = scannedCode;
        this.operatorUserId = operatorUserId;
        this.actionType = actionType;
        this.verificationMethod = verificationMethod;
        this.resultValid = resultValid;
        this.failureReason = failureReason;
        this.otpVerified = otpVerified;
        this.verifiedAt = Instant.now();
    }

    @PrePersist
    void prePersist() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        if (this.verifiedAt == null) {
            this.verifiedAt = Instant.now();
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getTouristId() {
        return touristId;
    }

    public String getScannedCode() {
        return scannedCode;
    }

    public UUID getOperatorUserId() {
        return operatorUserId;
    }

    public String getActionType() {
        return actionType;
    }

    public String getVerificationMethod() {
        return verificationMethod;
    }

    public boolean isResultValid() {
        return resultValid;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public boolean isOtpVerified() {
        return otpVerified;
    }

    public void setOtpVerified(boolean otpVerified) {
        this.otpVerified = otpVerified;
    }

    public Instant getVerifiedAt() {
        return verifiedAt;
    }
}
