package com.safar.blockchain;

/**
 * Cross-block contract for anchoring and verifying zero-PII Tourist ID hashes.
 */
public interface BlockchainIdService {

    String anchorId(String touristCode, String recordHash, long expiresAtEpoch);

    String revokeId(String touristCode);

    ChainVerification verify(String touristCode, String dbRecordHash);
}
