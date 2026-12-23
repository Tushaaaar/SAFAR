package com.safar.touristid;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "tourist_profiles")
public class TouristProfile {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "user_id", nullable = false, unique = true)
    private UUID userId;

    @Column(name = "tourist_code", length = 24, nullable = false, unique = true)
    private String touristCode;

    @Column(name = "full_name", length = 120, nullable = false)
    private String fullName;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "nationality", length = 2, nullable = false, columnDefinition = "CHAR(2)")
    private String nationality;

    @Column(name = "is_foreign", nullable = false)
    private boolean foreign;

    @Column(name = "doc_type", length = 16, nullable = false)
    private String docType;

    @Column(name = "doc_number_encrypted", nullable = false, columnDefinition = "TEXT")
    private String docNumberEncrypted;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "doc_blind_index", length = 64, nullable = false, columnDefinition = "CHAR(64)")
    private String docBlindIndex;

    @Column(name = "photo_url", columnDefinition = "TEXT")
    private String photoUrl;

    @Column(name = "phone", length = 24, nullable = false)
    private String phone;

    @Column(name = "emergency_contact", length = 24)
    private String emergencyContact;

    @Column(name = "safe_pin_hash", length = 100, nullable = false)
    private String safePinHash;

    @Column(name = "distress_pin_hash", length = 100, nullable = false)
    private String distressPinHash;

    @Column(name = "tracking_consent", nullable = false)
    private boolean trackingConsent;

    @Column(name = "consent_at")
    private Instant consentAt;

    @Column(name = "status", length = 16, nullable = false)
    private String status = "ACTIVE";

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "record_hash", length = 64, nullable = false, columnDefinition = "CHAR(64)")
    private String recordHash;

    @Column(name = "chain_sync_status", length = 16, nullable = false)
    private String chainSyncStatus = "PENDING";

    @Column(name = "blockchain_tx_hash", length = 80)
    private String blockchainTxHash;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected TouristProfile() {
    }

    public TouristProfile(
            UUID id,
            UUID userId,
            String touristCode,
            String fullName,
            String nationality,
            boolean foreign,
            String docType,
            String docNumberEncrypted,
            String docBlindIndex,
            String photoUrl,
            String phone,
            String emergencyContact,
            String safePinHash,
            String distressPinHash,
            boolean trackingConsent,
            Instant consentAt,
            String status,
            Instant expiresAt,
            String recordHash,
            String chainSyncStatus,
            String blockchainTxHash
    ) {
        this.id = id;
        this.userId = userId;
        this.touristCode = touristCode;
        this.fullName = fullName;
        this.nationality = nationality;
        this.foreign = foreign;
        this.docType = docType;
        this.docNumberEncrypted = docNumberEncrypted;
        this.docBlindIndex = docBlindIndex;
        this.photoUrl = photoUrl;
        this.phone = phone;
        this.emergencyContact = emergencyContact;
        this.safePinHash = safePinHash;
        this.distressPinHash = distressPinHash;
        this.trackingConsent = trackingConsent;
        this.consentAt = consentAt;
        this.status = status;
        this.expiresAt = expiresAt;
        this.recordHash = recordHash;
        this.chainSyncStatus = chainSyncStatus;
        this.blockchainTxHash = blockchainTxHash;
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

    public UUID getUserId() {
        return userId;
    }

    public String getTouristCode() {
        return touristCode;
    }

    public String getFullName() {
        return fullName;
    }

    public String getNationality() {
        return nationality;
    }

    public boolean isForeign() {
        return foreign;
    }

    public String getDocType() {
        return docType;
    }

    public String getDocNumberEncrypted() {
        return docNumberEncrypted;
    }

    public String getDocBlindIndex() {
        return docBlindIndex;
    }

    public String getPhotoUrl() {
        return photoUrl;
    }

    public void setPhotoUrl(String photoUrl) {
        this.photoUrl = photoUrl;
    }

    public String getPhone() {
        return phone;
    }

    public String getEmergencyContact() {
        return emergencyContact;
    }

    public String getSafePinHash() {
        return safePinHash;
    }

    public void setSafePinHash(String safePinHash) {
        this.safePinHash = safePinHash;
    }

    public String getDistressPinHash() {
        return distressPinHash;
    }

    public void setDistressPinHash(String distressPinHash) {
        this.distressPinHash = distressPinHash;
    }

    public boolean isTrackingConsent() {
        return trackingConsent;
    }

    public void setTrackingConsent(boolean trackingConsent) {
        this.trackingConsent = trackingConsent;
    }

    public Instant getConsentAt() {
        return consentAt;
    }

    public void setConsentAt(Instant consentAt) {
        this.consentAt = consentAt;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public String getRecordHash() {
        return recordHash;
    }

    public String getChainSyncStatus() {
        return chainSyncStatus;
    }

    public void setChainSyncStatus(String chainSyncStatus) {
        this.chainSyncStatus = chainSyncStatus;
    }

    public String getBlockchainTxHash() {
        return blockchainTxHash;
    }

    public void setBlockchainTxHash(String blockchainTxHash) {
        this.blockchainTxHash = blockchainTxHash;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
