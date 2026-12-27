package com.safar.billing;

public record PaymentOrderView(
        String gatewayMode,
        String razorpayKeyId,
        String gatewayOrderId,
        long amountPaise,
        String currency
) {
}
