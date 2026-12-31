package com.safar.billing;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RazorpayPaymentGatewayProdModeTest {

    private final SandboxPaymentGateway sandbox =
            new SandboxPaymentGateway("unit-test-webhook-secret-at-least-32-bytes");

    @Test
    void createOrderRefusesSandboxFallbackWhenSandboxDisallowed() {
        RazorpayPaymentGateway gateway = new RazorpayPaymentGateway("razorpay", "", "", sandbox, false);

        assertThatThrownBy(() -> gateway.createOrder(UUID.randomUUID(), 10_000L, "BK-1"))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode().value()).isEqualTo(503));
    }

    @Test
    void forgedSandboxTokenIsRejectedWhenSandboxDisallowed() {
        RazorpayPaymentGateway gateway = new RazorpayPaymentGateway("razorpay", "", "", sandbox, false);

        assertThat(gateway.verifySignature(
                "SANDBOX", "order_sandbox_x", "pay_x", "sandbox_sig_order_sandbox_x_pay_x")).isFalse();
    }

    @Test
    void sandboxStillWorksWhenAllowedForDemoProfiles() {
        RazorpayPaymentGateway gateway = new RazorpayPaymentGateway("razorpay", "", "", sandbox, true);

        assertThat(gateway.createOrder(UUID.randomUUID(), 10_000L, "BK-1").gatewayMode()).isEqualTo("SANDBOX");
    }
}
