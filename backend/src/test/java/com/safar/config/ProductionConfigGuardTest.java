package com.safar.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductionConfigGuardTest {

    private static MockEnvironment validProdEnv() {
        return new MockEnvironment()
                .withProperty("safar.jwt.secret", "x".repeat(48))
                .withProperty("safar.crypto.aes-key", "a".repeat(48))
                .withProperty("safar.crypto.blind-index-secret", "b".repeat(48))
                .withProperty("safar.crypto.qr-hmac-secret", "c".repeat(48))
                .withProperty("safar.payment.razorpay-webhook-secret", "d".repeat(48))
                .withProperty("safar.payment.razorpay-key-id", "rzp_test_studentPilotKey123")
                .withProperty("safar.payment.razorpay-key-secret", "rzp_test_secret_xyz")
                .withProperty("safar.payment.sandbox-allowed", "false")
                .withProperty("spring.datasource.password", "e".repeat(32))
                .withProperty("safar.cors.allowed-origin-patterns", "https://main.d12345.amplifyapp.com");
    }

    @Test
    void acceptsValidProductionConfigIncludingAmplifyAndRazorpayTestKeys() {
        assertThatCode(() -> new ProductionConfigGuard(validProdEnv()).verify()).doesNotThrowAnyException();
    }

    @Test
    void rejectsDevOnlySecret() {
        MockEnvironment env = validProdEnv()
                .withProperty("safar.jwt.secret", "safar-dev-only-jwt-secret-replace-in-prod-32bytes");
        assertThatThrownBy(() -> new ProductionConfigGuard(env).verify())
                .hasMessageContaining("safar.jwt.secret");
    }

    @Test
    void rejectsShortSecret() {
        MockEnvironment env = validProdEnv()
                .withProperty("safar.crypto.qr-hmac-secret", "too-short");
        assertThatThrownBy(() -> new ProductionConfigGuard(env).verify())
                .hasMessageContaining("safar.crypto.qr-hmac-secret");
    }

    @Test
    void rejectsWildcardOrHttpCorsInProd() {
        MockEnvironment env = validProdEnv()
                .withProperty("safar.cors.allowed-origin-patterns", "https://*.trycloudflare.com");
        assertThatThrownBy(() -> new ProductionConfigGuard(env).verify())
                .hasMessageContaining("CORS");
    }

    @Test
    void rejectsSandboxPaymentsAndDemoDbPasswordInProd() {
        assertThatThrownBy(() -> new ProductionConfigGuard(
                validProdEnv().withProperty("safar.payment.sandbox-allowed", "true")).verify())
                .hasMessageContaining("sandbox");
        assertThatThrownBy(() -> new ProductionConfigGuard(
                validProdEnv().withProperty("spring.datasource.password", "safar123")).verify())
                .hasMessageContaining("datasource");
    }

    @Test
    void prodProfileExcludesDemoSeedAndDisablesSwagger() throws IOException {
        try (InputStream prodIn = getClass().getResourceAsStream("/application-prod.yml");
             InputStream baseIn = getClass().getResourceAsStream("/application.yml")) {
            assertThat(prodIn).as("application-prod.yml exists").isNotNull();
            assertThat(baseIn).as("application.yml exists").isNotNull();

            String prod = new String(prodIn.readAllBytes(), StandardCharsets.UTF_8);
            String base = new String(baseIn.readAllBytes(), StandardCharsets.UTF_8);

            assertThat(prod).contains("locations: classpath:db/migration").doesNotContain("db/seed");
            assertThat(prod).contains("sandbox-allowed: false");
            assertThat(prod).doesNotContain("safar-dev-only");
            assertThat(base).contains("classpath:db/migration,classpath:db/seed");
        }
        assertThat(getClass().getResource("/db/migration/R__seed_demo.sql")).isNull();
        assertThat(getClass().getResource("/db/seed/R__seed_demo.sql")).isNotNull();
    }
}
