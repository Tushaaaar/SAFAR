package com.safar.blockchain;

import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Default in-memory mock implementation of {@link BlockchainIdService}.
 * Keeps Booth issuance fast and deterministic when the Hardhat node is not active.
 */
@Service
@Primary
public class MockBlockchainIdService implements BlockchainIdService {

    private final ConcurrentHashMap<String, AnchoredRecord> ledger = new ConcurrentHashMap<>();
    private final AtomicLong txSequence = new AtomicLong(1);

    @Override
    public String anchorId(String touristCode, String recordHash, long expiresAtEpoch) {
        String normalizedCode = normalizeRequired(touristCode, "touristCode");
        String normalizedHash = normalizeRequired(recordHash, "recordHash");
        String txHash = nextTxHash("ANCHOR", normalizedCode, normalizedHash);
        ledger.put(normalizedCode, new AnchoredRecord(normalizedHash, expiresAtEpoch, false, txHash));
        return txHash;
    }

    @Override
    public String revokeId(String touristCode) {
        String normalizedCode = normalizeRequired(touristCode, "touristCode");
        String txHash = nextTxHash("REVOKE", normalizedCode, "");
        ledger.compute(normalizedCode, (code, existing) -> {
            if (existing == null) {
                return new AnchoredRecord("", 0L, true, txHash);
            }
            return new AnchoredRecord(existing.recordHash(), existing.expiresAtEpoch(), true, txHash);
        });
        return txHash;
    }

    @Override
    public ChainVerification verify(String touristCode, String dbRecordHash) {
        String normalizedCode = normalizeRequired(touristCode, "touristCode");
        String normalizedDbHash = dbRecordHash == null ? "" : dbRecordHash.trim();
        AnchoredRecord existing = ledger.get(normalizedCode);
        if (existing == null) {
            return new ChainVerification(false, false, false, normalizedDbHash, null, 0L, null, "MOCK");
        }
        boolean hashMatches = !existing.recordHash().isEmpty()
                && existing.recordHash().equalsIgnoreCase(normalizedDbHash);
        return new ChainVerification(
                true,
                hashMatches,
                existing.revoked(),
                normalizedDbHash,
                existing.recordHash(),
                existing.expiresAtEpoch(),
                existing.txHash(),
                "MOCK"
        );
    }

    private String normalizeRequired(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be blank");
        }
        return value.trim().toUpperCase(Locale.ROOT);
    }

    private String nextTxHash(String action, String touristCode, String recordHash) {
        long seq = txSequence.getAndIncrement();
        String seed = action + ":" + touristCode + ":" + recordHash + ":" + seq;
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(seed.getBytes(StandardCharsets.UTF_8));
            return "0x" + HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }

    private record AnchoredRecord(String recordHash, long expiresAtEpoch, boolean revoked, String txHash) {
    }
}
