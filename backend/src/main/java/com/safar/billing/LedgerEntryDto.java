package com.safar.billing;

import java.time.Instant;
import java.util.UUID;

public record LedgerEntryDto(
        Long id,
        UUID entryGroupId,
        UUID bookingId,
        String accountCode,
        long debitPaise,
        long creditPaise,
        String note,
        Instant createdAt
) {
}
