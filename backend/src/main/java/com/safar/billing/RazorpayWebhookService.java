package com.safar.billing;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;

@Service
public class RazorpayWebhookService {

    private final byte[] webhookSecretBytes;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    public RazorpayWebhookService(
            @Value("${safar.payment.razorpay-webhook-secret:safar-dev-only-razorpay-webhook-secret}") String webhookSecret,
            PaymentTransactionRepository paymentTransactionRepository
    ) {
        this.webhookSecretBytes = webhookSecret.getBytes(StandardCharsets.UTF_8);
        this.paymentTransactionRepository = paymentTransactionRepository;
    }

    @Transactional
    public Map<String, String> handleWebhook(String rawBody, String signatureHeader) {
        if (rawBody == null || signatureHeader == null || signatureHeader.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Missing Razorpay webhook signature");
        }
        String expectedSig = SandboxPaymentGateway.computeHmacHex(webhookSecretBytes, rawBody);
        if (!SandboxPaymentGateway.constantTimeEquals(expectedSig, signatureHeader.trim())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid Razorpay webhook HMAC signature");
        }

        JsonNode root = jsonMapper.readTree(rawBody);
        JsonNode eventNode = root.get("event");
        String event = (eventNode != null && !eventNode.isNull()) ? eventNode.asText() : "unknown";

        JsonNode entity = root.path("payload").path("payment").path("entity");
        JsonNode orderNode = entity.get("order_id");
        JsonNode paymentNode = entity.get("id");
        String orderId = (orderNode != null && !orderNode.isNull()) ? orderNode.asText() : null;
        String paymentId = (paymentNode != null && !paymentNode.isNull()) ? paymentNode.asText() : null;

        if ("payment.failed".equalsIgnoreCase(event) && orderId != null && !orderId.isBlank()) {
            paymentTransactionRepository.findByGatewayOrderId(orderId).ifPresent(tx -> {
                if (!"CAPTURED".equalsIgnoreCase(tx.getStatus())) {
                    tx.setStatus("FAILED");
                    if (paymentId != null && !paymentId.isBlank()) {
                        tx.setGatewayPaymentId(paymentId);
                    }
                    paymentTransactionRepository.save(tx);
                }
            });
        } else if ("refund.processed".equalsIgnoreCase(event) && orderId != null && !orderId.isBlank()) {
            paymentTransactionRepository.findByGatewayOrderId(orderId).ifPresent(tx -> {
                tx.setStatus("REFUNDED");
                tx.setCapturedAt(Instant.now());
                paymentTransactionRepository.save(tx);
            });
        }

        return Map.of("status", "OK", "event", event);
    }
}
