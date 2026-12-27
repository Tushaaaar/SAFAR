package com.safar.blockchain;

public record ChainVerification(
        boolean anchored,
        boolean onChainMatch,
        boolean revoked,
        String dbRecordHash,
        String chainRecordHash,
        long expiresAtEpoch,
        String txHash,
        String mode
) {
}
