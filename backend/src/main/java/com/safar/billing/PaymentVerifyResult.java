package com.safar.billing;

public record PaymentVerifyResult(
        boolean verified,
        String gatewayMode,
        String gatewayOrderId,
        String gatewayPaymentId,
        String settlementStatus
) {
}
