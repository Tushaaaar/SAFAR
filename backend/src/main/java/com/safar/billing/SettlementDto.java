package com.safar.billing;

import java.time.Instant;
import java.util.UUID;

public record SettlementDto(
        UUID id,
        UUID bookingId,
        String bookingCode,
        String category,
        UUID orgId,
        long grossPaise,
        long safarCommissionPaise,
        long gstPaise,
        long tcsPaise,
        long operatorNetPaise,
        String status,
        UUID holdIncidentId,
        String holdReason,
        String invoiceNo,
        Instant updatedAt,
        Instant releasedAt
) {
}
