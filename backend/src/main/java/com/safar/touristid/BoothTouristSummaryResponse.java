package com.safar.touristid;

import java.time.Instant;
import java.util.UUID;

public record BoothTouristSummaryResponse(
        UUID touristId,
        String touristCode,
        String fullName,
        String nationality,
        boolean isForeign,
        String docType,
        String photoUrl,
        boolean trackingConsent,
        String status,
        Instant expiresAt,
        String qrToken,
        String recordHash,
        String chainSyncStatus,
        String blockchainTxHash,
        Instant createdAt
) {
}
