package com.safar.config;

import jakarta.annotation.PostConstruct;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Refuses to boot the {@code prod} profile with dev secrets, forgeable sandbox payments, or wildcard/cleartext CORS.
 */
@Component
@Profile("prod")
public class ProductionConfigGuard {

    private static final List<String> SECRET_KEYS = List.of(
            "safar.jwt.secret",
            "safar.crypto.aes-key",
            "safar.crypto.blind-index-secret",
            "safar.crypto.qr-hmac-secret",
            "safar.payment.razorpay-webhook-secret"
    );

    private final Environment env;

    public ProductionConfigGuard(Environment env) {
        this.env = env;
    }

    @PostConstruct
    public void verify() {
        List<String> problems = new ArrayList<>();
        for (String key : SECRET_KEYS) {
            String value = env.getProperty(key, "");
            if (value.contains("safar-dev-only")) {
                problems.add(key + " uses a safar-dev-only default");
            }
            if (value.getBytes(StandardCharsets.UTF_8).length < 32) {
                problems.add(key + " must be >= 32 bytes");
            }
        }
        if (env.getProperty("safar.payment.sandbox-allowed", Boolean.class, true)) {
            problems.add("safar.payment.sandbox-allowed must be false in prod (sandbox payments are forgeable)");
        }
        if (!env.getProperty("safar.payment.razorpay-key-id", "").startsWith("rzp_")
                || env.getProperty("safar.payment.razorpay-key-secret", "").isBlank()) {
            problems.add("Razorpay key id (rzp_*) and secret must be configured in prod");
        }
        String dbPassword = env.getProperty("spring.datasource.password", "");
        if ("safar123".equals(dbPassword) || dbPassword.length() < 16) {
            problems.add("spring.datasource.password must be a strong non-demo password (>= 16 chars)");
        }
        String cors = env.getProperty("safar.cors.allowed-origin-patterns", "");
        if (cors.isBlank() || cors.contains("*") || cors.contains("http://")) {
            problems.add("CORS origins must be explicit https origins without wildcards: " + cors);
        }
        if (!problems.isEmpty()) {
            throw new IllegalStateException("Production configuration rejected:\n - " + String.join("\n - ", problems));
        }
    }
}
