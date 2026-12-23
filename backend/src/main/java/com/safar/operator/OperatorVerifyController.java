package com.safar.operator;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Locale;

@RestController
@RequestMapping("/api/operator/verify")
public class OperatorVerifyController {

    private static final String SEED_TOURIST_CODE = "SAFAR-2026-0001";
    private static final Instant SEED_EXPIRES_AT = Instant.parse("2027-12-31T23:59:59Z");

    @GetMapping("/{code}")
    public VerifyTouristResponse verifyByCode(@PathVariable String code) {
        String normalizedCode = normalizeCode(code);
        return evaluateStub(normalizedCode, "MANUAL_CODE");
    }

    @PostMapping
    public VerifyTouristResponse verify(@RequestBody(required = false) VerifyTouristRequest request) {
        if (request != null && request.qrPayload() != null && !request.qrPayload().isBlank()) {
            String rawPayload = request.qrPayload().trim();
            int dotIndex = rawPayload.indexOf('.');
            if (dotIndex > 0) {
                String extractedCode = normalizeCode(rawPayload.substring(0, dotIndex));
                return evaluateStub(extractedCode, "QR_SIGNED");
            }
            return evaluateStub(normalizeCode(rawPayload), "MANUAL_CODE");
        }

        String manualCode = request != null ? normalizeCode(request.touristCode()) : "";
        return evaluateStub(manualCode, "MANUAL_CODE");
    }

    // shortcut: Day 1 stub accepts unsigned QR prefixes without DB logging; replace with VerifyService + QrTokenSigner + TouristLookupService + 32-char scanned_code cap on Day 2.
    private VerifyTouristResponse evaluateStub(String normalizedCode, String verificationMethod) {
        if (SEED_TOURIST_CODE.equals(normalizedCode)) {
            return new VerifyTouristResponse(
                    true,
                    "OK",
                    SEED_TOURIST_CODE,
                    "Emily Watson",
                    null,
                    "ACTIVE",
                    SEED_EXPIRES_AT,
                    verificationMethod
            );
        }

        String safeCode = normalizedCode.isEmpty() ? "UNKNOWN" : normalizedCode;
        return new VerifyTouristResponse(
                false,
                "NOT_FOUND",
                safeCode,
                null,
                null,
                "UNKNOWN",
                null,
                verificationMethod
        );
    }

    private String normalizeCode(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.trim().toUpperCase(Locale.ROOT);
    }
}
