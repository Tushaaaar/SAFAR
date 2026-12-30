package com.safar.blockchain;

import org.bouncycastle.jcajce.provider.digest.Keccak;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;

public final class RecordHasher {

    private RecordHasher() {
    }

    public static String compute(String touristCode,
                                 String fullName,
                                 String docType,
                                 String docBlindIndex,
                                 long expiresAtEpochSec) {
        String canonical = touristCode.trim()
                + "|" + fullName.trim()
                + "|" + docType.trim().toUpperCase(Locale.ROOT)
                + "|" + docBlindIndex.trim().toLowerCase(Locale.ROOT)
                + "|" + expiresAtEpochSec;
        try {
            byte[] sha = MessageDigest.getInstance("SHA-256")
                    .digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(sha);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    public static byte[] keccak256(byte[] input) {
        Keccak.Digest256 digest = new Keccak.Digest256();
        return digest.digest(input);
    }

    public static String keccak256Hex(String utf8) {
        return HexFormat.of().formatHex(keccak256(utf8.getBytes(StandardCharsets.UTF_8)));
    }

    public static String functionSelectorHex(String signature) {
        return "0x" + keccak256Hex(signature).substring(0, 8);
    }

    public static String normalizeBytes32Hex(String hex) {
        if (hex == null || hex.isBlank()) {
            return "0".repeat(64);
        }
        String clean = hex.trim().toLowerCase(Locale.ROOT);
        if (clean.startsWith("0x")) {
            clean = clean.substring(2);
        }
        if (clean.length() > 64) {
            throw new IllegalArgumentException("Expected at most 32 bytes (64 hex chars), got length " + clean.length());
        }
        if (!clean.matches("^[0-9a-f]*$")) {
            throw new IllegalArgumentException("Invalid hex string for bytes32");
        }
        return "0".repeat(64 - clean.length()) + clean;
    }
}
