package com.safar.blockchain;

public record BlockchainAuditDto(
        String touristCode,
        String fullName,
        String status,
        boolean anchored,
        boolean onChainMatch,
        boolean dbHashMatchesLiveRow,
        boolean tamperDetected,
        boolean revoked,
        String liveComputedHash,
        String dbStoredHash,
        String chainRecordHash,
        String txHash,
        String mode
) {
}
