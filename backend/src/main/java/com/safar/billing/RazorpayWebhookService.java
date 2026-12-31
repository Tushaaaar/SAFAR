package com.safar.billing;

import com.safar.marketplace.BookingQueryService;
import com.safar.marketplace.BookingSummaryView;
import org.springframework.beans.factory.annotation.Autowired;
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
    private final CommissionLedgerService commissionLedgerService;
    private final SettlementService settlementService;
    private final BookingQueryService bookingQueryService;
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    public RazorpayWebhookService(
            String webhookSecret,
            PaymentTransactionRepository paymentTransactionRepository
    ) {
        this(webhookSecret, paymentTransactionRepository, null, null, null);
    }

    @Autowired
    public RazorpayWebhookService(
            @Value("${safar.payment.razorpay-webhook-secret:safar-dev-only-razorpay-webhook-secret}") String webhookSecret,
            PaymentTransactionRepository paymentTransactionRepository,
            CommissionLedgerService commissionLedgerService,
            SettlementService settlementService,
            BookingQueryService bookingQueryService
    ) {
        this.webhookSecretBytes = webhookSecret.getBytes(StandardCharsets.UTF_8);
        this.paymentTransactionRepository = paymentTransactionRepository;
        this.commissionLedgerService = commissionLedgerService;
        this.settlementService = settlementService;
        this.bookingQueryService = bookingQueryService;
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
        String event = textOrNull(root.get("event"));
        if (event == null || event.isBlank()) {
            event = "unknown";
        }

        JsonNode entity = root.path("payload").path("payment").path("entity");
        String orderId = textOrNull(entity.get("order_id"));
        String paymentId = textOrNull(entity.get("id"));

        if ("payment.captured".equalsIgnoreCase(event) && orderId != null && !orderId.isBlank()) {
            final String resolvedPayId = (paymentId != null && !paymentId.isBlank()) ? paymentId : "pay_webhook";
            paymentTransactionRepository.findByGatewayOrderId(orderId).ifPresent(tx -> {
                JsonNode amountNode = entity.get("amount");
                if (amountNode != null && !amountNode.isNull() && amountNode.asLong(tx.getAmountPaise()) != tx.getAmountPaise()) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Webhook amount mismatch for order " + orderId);
                }
                if (!"CAPTURED".equalsIgnoreCase(tx.getStatus())) {
                    tx.setGatewayPaymentId(resolvedPayId);
                    tx.setGatewaySignature(signatureHeader.trim());
                    tx.setStatus("CAPTURED");
                    tx.setCapturedAt(Instant.now());
                    paymentTransactionRepository.save(tx);

                    if (bookingQueryService != null && commissionLedgerService != null && settlementService != null) {
                        BookingSummaryView booking = bookingQueryService.findById(tx.getBookingId()).orElse(null);
                        if (booking != null) {
                            CommissionQuote quote = commissionLedgerService.quote(booking.category(), tx.getAmountPaise());
                            commissionLedgerService.postBookingCaptureEntries(
                                    tx.getBookingId(), "Webhook " + orderId + " / " + resolvedPayId, quote);
                            settlementService.createOrGetEscrowSettlement(tx.getBookingId(), booking.orgId(), quote);
                        }
                    }
                }
                if (bookingQueryService != null) {
                    bookingQueryService.markBookingConfirmedIfPending(tx.getBookingId());
                }
            });
        } else if ("payment.failed".equalsIgnoreCase(event) && orderId != null && !orderId.isBlank()) {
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

    private static String textOrNull(JsonNode node) {
        return (node == null || node.isNull()) ? null : node.asString("");
    }
}
