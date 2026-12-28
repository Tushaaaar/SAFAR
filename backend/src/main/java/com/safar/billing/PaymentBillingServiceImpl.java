package com.safar.billing;

import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.UUID;

@Service
@Primary
public class PaymentBillingServiceImpl implements PaymentBillingService {

    private final PaymentTransactionRepository paymentTransactionRepository;
    private final RazorpayPaymentGateway paymentGateway;
    private final CommissionLedgerService commissionLedgerService;
    private final SettlementService settlementService;

    public PaymentBillingServiceImpl(PaymentTransactionRepository paymentTransactionRepository,
                                     RazorpayPaymentGateway paymentGateway,
                                     CommissionLedgerService commissionLedgerService,
                                     SettlementService settlementService) {
        this.paymentTransactionRepository = paymentTransactionRepository;
        this.paymentGateway = paymentGateway;
        this.commissionLedgerService = commissionLedgerService;
        this.settlementService = settlementService;
    }

    @Override
    @Transactional(readOnly = true)
    public CommissionQuote quoteCommission(String category, UUID orgId, long grossPaise) {
        return commissionLedgerService.quote(category, grossPaise);
    }

    @Override
    @Transactional
    public PaymentOrderView createPaymentOrder(UUID bookingId, UUID touristId, long grossPaise, String bookingCode) {
        PaymentOrderView order = paymentGateway.createOrder(bookingId, grossPaise, bookingCode);
        PaymentTransaction tx = new PaymentTransaction(
                UUID.randomUUID(),
                bookingId,
                touristId,
                order.gatewayMode(),
                order.gatewayOrderId(),
                grossPaise,
                order.currency()
        );
        paymentTransactionRepository.save(tx);
        return order;
    }

    @Override
    @Transactional
    public PaymentVerifyResult verifyAndCapture(UUID bookingId,
                                                UUID touristId,
                                                UUID orgId,
                                                CommissionQuote quote,
                                                String orderId,
                                                String paymentId,
                                                String signature) {
        PaymentTransaction tx = paymentTransactionRepository.findByGatewayOrderId(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment order not found"));

        // SEC-9 / P5: Enforce strict server-side (bookingId, touristId, amountPaise) binding
        if (!tx.getBookingId().equals(bookingId) || !tx.getTouristId().equals(touristId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payment order does not belong to this booking or tourist");
        }
        if (tx.getAmountPaise() != quote.grossPaise()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payment amount mismatch against server quote");
        }

        // P6: Idempotent replay check — duplicate verify call creates zero duplicate ledger rows
        if ("CAPTURED".equalsIgnoreCase(tx.getStatus())) {
            Settlement existing = settlementService.createOrGetEscrowSettlement(bookingId, orgId, quote);
            return new PaymentVerifyResult(
                    true,
                    tx.getGatewayMode(),
                    tx.getGatewayOrderId(),
                    tx.getGatewayPaymentId(),
                    existing.getStatus()
            );
        }

        boolean validSignature = paymentGateway.verifySignature(tx.getGatewayMode(), orderId, paymentId, signature);
        if (!validSignature) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid payment gateway HMAC signature");
        }

        tx.setGatewayPaymentId(paymentId);
        tx.setGatewaySignature(signature);
        tx.setStatus("CAPTURED");
        tx.setCapturedAt(Instant.now());
        paymentTransactionRepository.save(tx);

        commissionLedgerService.postBookingCaptureEntries(bookingId, "Order " + orderId + " / " + paymentId, quote);
        Settlement settlement = settlementService.createOrGetEscrowSettlement(bookingId, orgId, quote);

        return new PaymentVerifyResult(
                true,
                tx.getGatewayMode(),
                orderId,
                paymentId,
                settlement.getStatus()
        );
    }

    @Override
    @Transactional
    public void releaseSettlementForBooking(UUID bookingId, String triggerReason) {
        settlementService.releaseSettlement(bookingId, triggerReason);
    }

    @Override
    @Transactional
    public void holdSettlementForSafetyIncident(UUID bookingId, UUID incidentId, String reason) {
        settlementService.holdForSafetyIncident(bookingId, incidentId, reason);
    }
}
