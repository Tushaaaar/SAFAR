package com.safar.billing;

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
@Table(name = "payment_transactions")
public class PaymentTransaction {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "booking_id", nullable = false)
    private UUID bookingId;

    @Column(name = "tourist_id", nullable = false)
    private UUID touristId;

    @Column(name = "gateway_mode", length = 16, nullable = false)
    private String gatewayMode;

    @Column(name = "gateway_order_id", length = 64, nullable = false, unique = true)
    private String gatewayOrderId;

    @Column(name = "gateway_payment_id", length = 64)
    private String gatewayPaymentId;

    @Column(name = "gateway_signature", length = 160)
    private String gatewaySignature;

    @Column(name = "amount_paise", nullable = false)
    private long amountPaise;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "currency", length = 3, nullable = false, columnDefinition = "CHAR(3)")
    private String currency = "INR";

    @Column(name = "status", length = 16, nullable = false)
    private String status = "CREATED";

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "captured_at")
    private Instant capturedAt;

    protected PaymentTransaction() {
    }

    public PaymentTransaction(UUID id,
                              UUID bookingId,
                              UUID touristId,
                              String gatewayMode,
                              String gatewayOrderId,
                              long amountPaise,
                              String currency) {
        this.id = id;
        this.bookingId = bookingId;
        this.touristId = touristId;
        this.gatewayMode = gatewayMode;
        this.gatewayOrderId = gatewayOrderId;
        this.amountPaise = amountPaise;
        this.currency = currency != null ? currency : "INR";
        this.status = "CREATED";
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

    public UUID getBookingId() {
        return bookingId;
    }

    public UUID getTouristId() {
        return touristId;
    }

    public String getGatewayMode() {
        return gatewayMode;
    }

    public String getGatewayOrderId() {
        return gatewayOrderId;
    }

    public String getGatewayPaymentId() {
        return gatewayPaymentId;
    }

    public void setGatewayPaymentId(String gatewayPaymentId) {
        this.gatewayPaymentId = gatewayPaymentId;
    }

    public String getGatewaySignature() {
        return gatewaySignature;
    }

    public void setGatewaySignature(String gatewaySignature) {
        this.gatewaySignature = gatewaySignature;
    }

    public long getAmountPaise() {
        return amountPaise;
    }

    public String getCurrency() {
        return currency;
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

    public Instant getCapturedAt() {
        return capturedAt;
    }

    public void setCapturedAt(Instant capturedAt) {
        this.capturedAt = capturedAt;
    }
}
