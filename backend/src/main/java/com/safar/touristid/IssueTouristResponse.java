package com.safar.touristid;

import java.time.Instant;
import java.util.UUID;

public record IssueTouristResponse(
        UUID touristId,
        UUID userId,
        String username,
        String temporaryPassword,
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
        String blockchainTxHash
) {
}
