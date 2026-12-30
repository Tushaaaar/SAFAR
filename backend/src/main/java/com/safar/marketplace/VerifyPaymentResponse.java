package com.safar.marketplace;

import com.safar.billing.PaymentVerifyResult;

public record VerifyPaymentResponse(
        BookingViewResponse booking,
        PaymentVerifyResult payment
) {
}
