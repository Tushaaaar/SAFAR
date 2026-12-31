package com.safar.billing;

import com.safar.marketplace.BookingQueryService;
import com.safar.marketplace.BookingSummaryView;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RazorpayWebhookServiceTest {

    private static final String SECRET = "webhook-unit-test-secret-at-least-32-bytes";

    @Test
    void paymentCapturedWebhookReconcilesTransactionLedgerEscrowAndBookingIdempotently() {
        PaymentTransactionRepository txRepo = mock(PaymentTransactionRepository.class);
        CommissionLedgerService ledger = mock(CommissionLedgerService.class);
        SettlementService settlements = mock(SettlementService.class);
        BookingQueryService bookings = mock(BookingQueryService.class);

        UUID bookingId = UUID.randomUUID();
        UUID touristId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();
        PaymentTransaction tx = new PaymentTransaction(
                UUID.randomUUID(), bookingId, touristId, "RAZORPAY", "order_rzp_1001", 400_000L, "INR");

        when(txRepo.findByGatewayOrderId("order_rzp_1001")).thenReturn(Optional.of(tx));
        when(bookings.findById(bookingId)).thenReturn(Optional.of(new BookingSummaryView(
                bookingId, "BK-2026-001", touristId, orgId, UUID.randomUUID(), "HOTEL", null, 400_000L, "PENDING_PAYMENT")));
        CommissionQuote quote = new CommissionQuote("HOTEL", 400_000L, 1200, 48_000L, 8_640L, 2_000L, 341_360L);
        when(ledger.quote("HOTEL", 400_000L)).thenReturn(quote);

        RazorpayWebhookService svc = new RazorpayWebhookService(SECRET, txRepo, ledger, settlements, bookings);

        String body = "{\"event\":\"payment.captured\",\"payload\":{\"payment\":{\"entity\":{\"id\":\"pay_rzp_9001\",\"order_id\":\"order_rzp_1001\",\"amount\":400000}}}}";
        String sig = new SandboxPaymentGateway(SECRET).signRawPayload(body);

        var res1 = svc.handleWebhook(body, sig);
        assertThat(res1).containsEntry("status", "OK").containsEntry("event", "payment.captured");
        assertThat(tx.getStatus()).isEqualTo("CAPTURED");
        assertThat(tx.getGatewayPaymentId()).isEqualTo("pay_rzp_9001");
        verify(ledger, times(1)).postBookingCaptureEntries(eq(bookingId), any(), eq(quote));
        verify(settlements, times(1)).createOrGetEscrowSettlement(bookingId, orgId, quote);
        verify(bookings, times(1)).markBookingConfirmedIfPending(bookingId);

        // Replay of identical webhook must NOT post duplicate ledger entries
        svc.handleWebhook(body, sig);
        verify(ledger, times(1)).postBookingCaptureEntries(eq(bookingId), any(), eq(quote));
    }

    @Test
    void rejectsAmountMismatchOnCapturedWebhook() {
        PaymentTransactionRepository txRepo = mock(PaymentTransactionRepository.class);
        UUID bookingId = UUID.randomUUID();
        PaymentTransaction tx = new PaymentTransaction(
                UUID.randomUUID(), bookingId, UUID.randomUUID(), "RAZORPAY", "order_rzp_bad", 400_000L, "INR");
        when(txRepo.findByGatewayOrderId("order_rzp_bad")).thenReturn(Optional.of(tx));

        RazorpayWebhookService svc = new RazorpayWebhookService(
                SECRET, txRepo, mock(CommissionLedgerService.class), mock(SettlementService.class), mock(BookingQueryService.class));
        String body = "{\"event\":\"payment.captured\",\"payload\":{\"payment\":{\"entity\":{\"id\":\"pay_1\",\"order_id\":\"order_rzp_bad\",\"amount\":100}}}}";
        String sig = new SandboxPaymentGateway(SECRET).signRawPayload(body);

        assertThatThrownBy(() -> svc.handleWebhook(body, sig))
                .isInstanceOf(ResponseStatusException.class);
    }
}
