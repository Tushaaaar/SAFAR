package com.safar.touristid;

import java.time.Instant;
import java.util.UUID;

public record TouristSelfProfileResponse(
        UUID touristId,
        String touristCode,
        String fullName,
        String nationality,
        boolean isForeign,
        String docType,
        String photoUrl,
        String phone,
        String emergencyContact,
        boolean trackingConsent,
        Instant consentAt,
        String status,
        Instant expiresAt,
        String qrToken,
        String recordHash,
        String chainSyncStatus,
        String blockchainTxHash
) {
}
