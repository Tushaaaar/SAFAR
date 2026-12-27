package com.safar.billing;

import java.util.UUID;

public interface PaymentBillingService {
    CommissionQuote quoteCommission(String category, UUID orgId, long grossPaise);
    PaymentOrderView createPaymentOrder(UUID bookingId, UUID touristId, long grossPaise, String bookingCode);
    PaymentVerifyResult verifyAndCapture(UUID bookingId, UUID touristId, UUID orgId, CommissionQuote quote,
                                         String orderId, String paymentId, String signature);
    void releaseSettlementForBooking(UUID bookingId, String triggerReason);
    void holdSettlementForSafetyIncident(UUID bookingId, UUID incidentId, String reason);
}
