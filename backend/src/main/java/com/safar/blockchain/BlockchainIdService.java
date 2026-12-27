package com.safar.blockchain;

public interface BlockchainIdService {
    String anchorId(String touristCode, String recordHash, long expiresAtEpoch);
    String revokeId(String touristCode);
    ChainVerification verify(String touristCode, String dbRecordHash);
}
