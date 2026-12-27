package com.safar.blockchain;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Profile("!chain")
public class MockBlockchainIdService implements BlockchainIdService {

    private record Entry(String recordHash, long expiresAtEpoch, boolean revoked, String txHash) {}

    private final Map<String, Entry> ledger = new ConcurrentHashMap<>();

    public MockBlockchainIdService() {
        ledger.put(
                "SAFAR-2026-0001",
                new Entry(
                        "8c538b3c114480d9bebc6849211a2a4e5b82dc00045e3dd195828bb9f91d3169",
                        1830297599L,
                        false,
                        "0xseed000000000000000000000000000000000000000000000000000000000001"
                )
        );
    }

    @Override
    public String anchorId(String touristCode, String recordHash, long expiresAtEpoch) {
        Objects.requireNonNull(touristCode, "touristCode must not be null");
        Objects.requireNonNull(recordHash, "recordHash must not be null");
        String txHash = deterministicTxHash("ANCHOR|" + touristCode + "|" + recordHash + "|" + expiresAtEpoch);
        ledger.put(touristCode, new Entry(recordHash, expiresAtEpoch, false, txHash));
        return txHash;
    }

    @Override
    public String revokeId(String touristCode) {
        Objects.requireNonNull(touristCode, "touristCode must not be null");
        Entry existing = ledger.get(touristCode);
        String txHash = deterministicTxHash("REVOKE|" + touristCode);
        if (existing != null) {
            ledger.put(touristCode, new Entry(existing.recordHash(), existing.expiresAtEpoch(), true, txHash));
        } else {
            ledger.put(touristCode, new Entry("", 0L, true, txHash));
        }
        return txHash;
    }

    @Override
    public ChainVerification verify(String touristCode, String dbRecordHash) {
        Entry entry = ledger.get(touristCode);
        if (entry == null) {
            return new ChainVerification(false, false, false, dbRecordHash, null, 0L, null, "MOCK");
        }
        boolean matches = entry.recordHash() != null && entry.recordHash().equalsIgnoreCase(dbRecordHash);
        return new ChainVerification(
                true,
                matches,
                entry.revoked(),
                dbRecordHash,
                entry.recordHash(),
                entry.expiresAtEpoch(),
                entry.txHash(),
                "MOCK"
        );
    }

    private static String deterministicTxHash(String payload) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(payload.getBytes(StandardCharsets.UTF_8));
            return "0x" + HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
