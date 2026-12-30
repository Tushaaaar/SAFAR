package com.safar.billing;

import java.time.Instant;
import java.util.UUID;

public record InvoiceDto(
        String invoiceNo,
        UUID bookingId,
        String bookingCode,
        String category,
        UUID orgId,
        String platformGstin,
        long grossPaise,
        long safarCommissionPaise,
        long gstPaise,
        long tcsPaise,
        long operatorNetPaise,
        String settlementStatus,
        Instant issuedAt
) {
}
