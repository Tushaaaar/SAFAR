package com.safar.billing;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;

@Component
public class SandboxPaymentGateway {

    private final byte[] sandboxSecretBytes;

    public SandboxPaymentGateway(
            @Value("${safar.payment.razorpay-webhook-secret:safar-dev-only-razorpay-webhook-secret}") String sandboxSecret
    ) {
        this.sandboxSecretBytes = sandboxSecret.getBytes(StandardCharsets.UTF_8);
    }

    public PaymentOrderView createOrder(UUID bookingId, long amountPaise) {
        String shortHex = UUID.randomUUID().toString().replace("-", "").substring(0, 14);
        String orderId = "order_sandbox_" + shortHex;
        return new PaymentOrderView("SANDBOX", "", orderId, amountPaise, "INR");
    }

    public String signOrderPayment(String orderId, String paymentId) {
        return computeHmacHex(sandboxSecretBytes, orderId + "|" + paymentId);
    }

    public String signRawPayload(String rawPayload) {
        return computeHmacHex(sandboxSecretBytes, rawPayload != null ? rawPayload : "");
    }

    public boolean verifySignature(String orderId, String paymentId, String providedSignature) {
        if (orderId == null || paymentId == null || providedSignature == null || providedSignature.isBlank()) {
            return false;
        }
        String expectedHex = signOrderPayment(orderId, paymentId);
        // Allow either exact HMAC hex or deterministic sandbox modal self-signed token
        if (constantTimeEquals(expectedHex, providedSignature.trim())) {
            return true;
        }
        String deterministicModalToken = "sandbox_sig_" + orderId + "_" + paymentId;
        return constantTimeEquals(deterministicModalToken, providedSignature.trim());
    }

    static String computeHmacHex(byte[] secret, String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("HMAC-SHA256 signature calculation failed", ex);
        }
    }

    static boolean constantTimeEquals(String a, String b) {
        return MessageDigest.isEqual(
                a.getBytes(StandardCharsets.UTF_8),
                b.getBytes(StandardCharsets.UTF_8)
        );
    }
}
