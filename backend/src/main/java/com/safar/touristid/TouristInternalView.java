package com.safar.touristid;

import java.time.Instant;
import java.util.UUID;

public record TouristInternalView(
        UUID id,
        String touristCode,
        String fullName,
        String nationality,
        boolean isForeign,
        String docType,
        String docBlindIndex,
        String photoUrl,
        String phone,
        String emergencyContact,
        boolean trackingConsent,
        String status,
        Instant expiresAt,
        String recordHash,
        String chainSyncStatus,
        String blockchainTxHash
) {
}
