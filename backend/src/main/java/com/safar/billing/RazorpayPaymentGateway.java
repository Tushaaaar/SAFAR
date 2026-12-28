package com.safar.billing;

import com.razorpay.Order;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Component
public class RazorpayPaymentGateway {

    private static final Logger log = LoggerFactory.getLogger(RazorpayPaymentGateway.class);

    private final String configuredMode;
    private final String razorpayKeyId;
    private final byte[] razorpaySecretBytes;
    private final boolean liveRazorpayConfigured;
    private final SandboxPaymentGateway sandboxGateway;

    public RazorpayPaymentGateway(
            @Value("${safar.payment.mode:razorpay}") String configuredMode,
            @Value("${safar.payment.razorpay-key-id:}") String razorpayKeyId,
            @Value("${safar.payment.razorpay-key-secret:}") String razorpayKeySecret,
            SandboxPaymentGateway sandboxGateway
    ) {
        this.configuredMode = configuredMode != null ? configuredMode.trim() : "razorpay";
        this.razorpayKeyId = razorpayKeyId != null ? razorpayKeyId.trim() : "";
        String secret = razorpayKeySecret != null ? razorpayKeySecret.trim() : "";
        this.razorpaySecretBytes = secret.getBytes(StandardCharsets.UTF_8);
        this.liveRazorpayConfigured = "razorpay".equalsIgnoreCase(this.configuredMode)
                && this.razorpayKeyId.startsWith("rzp_")
                && !secret.isEmpty();
        this.sandboxGateway = sandboxGateway;
    }

    public PaymentOrderView createOrder(UUID bookingId, long amountPaise, String bookingCode) {
        if (!liveRazorpayConfigured) {
            return sandboxGateway.createOrder(bookingId, amountPaise);
        }
        try {
            RazorpayClient client = new RazorpayClient(
                    razorpayKeyId,
                    new String(razorpaySecretBytes, StandardCharsets.UTF_8)
            );
            JSONObject orderReq = new JSONObject();
            orderReq.put("amount", amountPaise);
            orderReq.put("currency", "INR");
            orderReq.put("receipt", bookingCode != null ? bookingCode : bookingId.toString());
            orderReq.put("payment_capture", 1);

            Order order = client.orders.create(orderReq);
            String gatewayOrderId = order.get("id");
            return new PaymentOrderView("RAZORPAY", razorpayKeyId, gatewayOrderId, amountPaise, "INR");
        } catch (RazorpayException ex) {
            log.warn("Razorpay API unreachable ({}), automatically falling back to offline SANDBOX gateway", ex.getMessage());
            return sandboxGateway.createOrder(bookingId, amountPaise);
        }
    }

    public boolean verifySignature(String gatewayMode, String orderId, String paymentId, String signature) {
        if ("SANDBOX".equalsIgnoreCase(gatewayMode)) {
            return sandboxGateway.verifySignature(orderId, paymentId, signature);
        }
        if (orderId == null || paymentId == null || signature == null || signature.isBlank() || razorpaySecretBytes.length == 0) {
            return false;
        }
        String expectedHex = SandboxPaymentGateway.computeHmacHex(razorpaySecretBytes, orderId + "|" + paymentId);
        return SandboxPaymentGateway.constantTimeEquals(expectedHex, signature.trim().toLowerCase());
    }
}
