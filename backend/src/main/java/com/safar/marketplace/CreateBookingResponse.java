package com.safar.marketplace;

import com.safar.billing.PaymentOrderView;

public record CreateBookingResponse(
        BookingViewResponse booking,
        PaymentOrderView paymentOrder
) {
}
