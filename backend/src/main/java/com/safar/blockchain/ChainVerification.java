package com.safar.blockchain;

/**
 * Result of comparing the database record hash against the blockchain registry.
 */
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
