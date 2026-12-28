package com.safar.billing;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ledger_entries")
public class LedgerEntry {

    public static final String ACC_ESCROW_CASH = "1000_ESCROW_CASH";
    public static final String ACC_SAFAR_COMMISSION_REV = "4000_SAFAR_COMMISSION_REV";
    public static final String ACC_GST_PAYABLE = "2100_GST_PAYABLE";
    public static final String ACC_TCS_PAYABLE = "2200_TCS_PAYABLE";
    public static final String ACC_OPERATOR_PAYABLE = "2000_OPERATOR_PAYABLE";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "entry_group_id", nullable = false, updatable = false)
    private UUID entryGroupId;

    @Column(name = "booking_id", nullable = false, updatable = false)
    private UUID bookingId;

    @Column(name = "account_code", length = 32, nullable = false, updatable = false)
    private String accountCode;

    @Column(name = "debit_paise", nullable = false, updatable = false)
    private long debitPaise;

    @Column(name = "credit_paise", nullable = false, updatable = false)
    private long creditPaise;

    @Column(name = "note", columnDefinition = "TEXT", updatable = false)
    private String note;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected LedgerEntry() {
    }

    public LedgerEntry(UUID entryGroupId,
                       UUID bookingId,
                       String accountCode,
                       long debitPaise,
                       long creditPaise,
                       String note) {
        this.entryGroupId = entryGroupId;
        this.bookingId = bookingId;
        this.accountCode = accountCode;
        this.debitPaise = debitPaise;
        this.creditPaise = creditPaise;
        this.note = note;
        this.createdAt = Instant.now();
    }

    @PrePersist
    void prePersist() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public UUID getEntryGroupId() {
        return entryGroupId;
    }

    public UUID getBookingId() {
        return bookingId;
    }

    public String getAccountCode() {
        return accountCode;
    }

    public long getDebitPaise() {
        return debitPaise;
    }

    public long getCreditPaise() {
        return creditPaise;
    }

    public String getNote() {
        return note;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
