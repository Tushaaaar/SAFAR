package com.safar.touristid;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;

@Component
public class QrTokenSigner {

    public record QrVerification(
            boolean valid,
            String reason,
            String touristCode,
            long expiresAtEpochSec
    ) {
    }

    private final byte[] qrSecretBytes;

    public QrTokenSigner(
            @Value("${safar.crypto.qr-hmac-secret:safar-dev-only-qr-hmac-secret-key}") String qrHmacSecret
    ) {
        this.qrSecretBytes = qrHmacSecret.getBytes(StandardCharsets.UTF_8);
    }

    public String sign(String touristCode, long expiresAtEpochSec) {
        if (touristCode == null || touristCode.isBlank()) {
            throw new IllegalArgumentException("touristCode must not be blank");
        }
        String payload = touristCode.trim() + "." + expiresAtEpochSec;
        String sig = Base64.getUrlEncoder().withoutPadding().encodeToString(hmacSha256(payload));
        return payload + "." + sig;
    }

    public QrVerification verify(String token) {
        return verify(token, Instant.now());
    }

    public QrVerification verify(String token, Instant now) {
        if (token == null || token.isBlank()) {
            return new QrVerification(false, "MALFORMED_QR", null, 0L);
        }
        String[] parts = token.trim().split("\\.", -1);
        if (parts.length != 3 || parts[0].isBlank() || parts[1].isBlank() || parts[2].isBlank()) {
            return new QrVerification(false, "MALFORMED_QR", null, 0L);
        }
        String code = parts[0];
        long epochSec;
        try {
            epochSec = Long.parseLong(parts[1]);
        } catch (NumberFormatException ex) {
            return new QrVerification(false, "MALFORMED_QR", code, 0L);
        }

        byte[] expected = hmacSha256(code + "." + epochSec);
        byte[] actual;
        try {
            actual = Base64.getUrlDecoder().decode(parts[2]);
        } catch (IllegalArgumentException ex) {
            return new QrVerification(false, "INVALID_SIGNATURE", code, epochSec);
        }

        if (!MessageDigest.isEqual(expected, actual)) {
            return new QrVerification(false, "INVALID_SIGNATURE", code, epochSec);
        }
        if (Instant.ofEpochSecond(epochSec).isBefore(now)) {
            return new QrVerification(false, "QR_EXPIRED", code, epochSec);
        }
        return new QrVerification(true, "OK", code, epochSec);
    }

    private byte[] hmacSha256(String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(qrSecretBytes, "HmacSHA256"));
            return mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("HMAC-SHA256 QR signing failed", ex);
        }
    }
}
