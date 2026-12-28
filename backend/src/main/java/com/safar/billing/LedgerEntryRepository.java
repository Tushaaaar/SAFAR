package com.safar.billing;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, Long> {
    List<LedgerEntry> findByBookingIdOrderByIdAsc(UUID bookingId);
    List<LedgerEntry> findTop100ByOrderByIdDesc();

    @Query("SELECT COALESCE(SUM(le.debitPaise), 0) FROM LedgerEntry le")
    long sumTotalDebitPaise();

    @Query("SELECT COALESCE(SUM(le.creditPaise), 0) FROM LedgerEntry le")
    long sumTotalCreditPaise();
}
