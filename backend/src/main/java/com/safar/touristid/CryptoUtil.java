package com.safar.touristid;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

@Component
public class CryptoUtil {

    private static final String AES_GCM = "AES/GCM/NoPadding";
    private static final int GCM_IV_BYTES = 12;
    private static final int GCM_TAG_BITS = 128;

    private final SecretKeySpec aesKeySpec;
    private final byte[] blindSecretBytes;
    private final SecureRandom secureRandom = new SecureRandom();

    public CryptoUtil(
            @Value("${safar.crypto.aes-key:safar-dev-only-aes256-key-32byte}") String aesKey,
            @Value("${safar.crypto.blind-index-secret:safar-dev-only-hmac-blind-idx-key}") String blindIndexSecret
    ) {
        byte[] raw = aesKey.getBytes(StandardCharsets.UTF_8);
        byte[] keyBytes = (raw.length == 16 || raw.length == 24 || raw.length == 32) ? raw : sha256Bytes(raw);
        this.aesKeySpec = new SecretKeySpec(keyBytes, "AES");
        this.blindSecretBytes = blindIndexSecret.getBytes(StandardCharsets.UTF_8);
    }

    public String encrypt(String plainText) {
        if (plainText == null) {
            throw new IllegalArgumentException("plainText must not be null");
        }
        try {
            byte[] iv = new byte[GCM_IV_BYTES];
            secureRandom.nextBytes(iv);

            Cipher cipher = Cipher.getInstance(AES_GCM);
            cipher.init(Cipher.ENCRYPT_MODE, aesKeySpec, new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));

            byte[] combined = new byte[iv.length + encrypted.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(encrypted, 0, combined, iv.length, encrypted.length);
            return Base64.getEncoder().encodeToString(combined);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("AES-256-GCM encryption failed", ex);
        }
    }

    public String decrypt(String base64Payload) {
        if (base64Payload == null || base64Payload.isBlank()) {
            throw new IllegalArgumentException("Ciphertext must not be blank");
        }
        try {
            byte[] combined = Base64.getDecoder().decode(base64Payload.trim());
            if (combined.length <= GCM_IV_BYTES + 16) {
                throw new IllegalArgumentException("Ciphertext too short for AES-GCM");
            }
            byte[] iv = Arrays.copyOfRange(combined, 0, GCM_IV_BYTES);
            byte[] cipherBytes = Arrays.copyOfRange(combined, GCM_IV_BYTES, combined.length);

            Cipher cipher = Cipher.getInstance(AES_GCM);
            cipher.init(Cipher.DECRYPT_MODE, aesKeySpec, new GCMParameterSpec(GCM_TAG_BITS, iv));
            return new String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException ex) {
            throw new IllegalArgumentException("Invalid or tampered AES-256-GCM ciphertext", ex);
        }
    }

    public String computeBlindIndex(String docType, String docNumber) {
        if (docType == null || docNumber == null || docType.isBlank() || docNumber.isBlank()) {
            throw new IllegalArgumentException("docType and docNumber are required");
        }
        String normalized = docType.trim().toUpperCase(Locale.ROOT)
                + ":"
                + docNumber.trim().replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(blindSecretBytes, "HmacSHA256"));
            byte[] hmac = mac.doFinal(normalized.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hmac);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("HMAC-SHA256 blind index failure", ex);
        }
    }

    public static String computeRecordHash(String touristCode,
                                           String fullName,
                                           String docType,
                                           String docBlindIndex,
                                           long expiresAtEpochSec) {
        String canonical = touristCode.trim()
                + "|" + fullName.trim()
                + "|" + docType.trim().toUpperCase(Locale.ROOT)
                + "|" + docBlindIndex.trim().toLowerCase(Locale.ROOT)
                + "|" + expiresAtEpochSec;
        return HexFormat.of().formatHex(sha256Bytes(canonical.getBytes(StandardCharsets.UTF_8)));
    }

    private static byte[] sha256Bytes(byte[] data) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(data);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
