package com.safar.operator;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class VerifyTouristZeroPiiTest {

    private static final Set<String> EXACT_EIGHT_ALLOWED_KEYS = Set.of(
            "valid",
            "reason",
            "touristCode",
            "fullName",
            "photoUrl",
            "status",
            "expiresAt",
            "verificationMethod"
    );

    @Test
    void serializesStrictlyEightZeroPiiKeysWithJackson3JsonMapper() {
        JsonMapper jsonMapper = JsonMapper.builder().build();
        VerifyTouristResponse response = new VerifyTouristResponse(
                true,
                "OK",
                "SAFAR-2026-0001",
                "Emily Watson",
                "/api/files/photos/emily.jpg",
                "ACTIVE",
                Instant.parse("2027-12-31T23:59:59Z"),
                "QR_SIGNED"
        );

        String json = jsonMapper.writeValueAsString(response);
        JsonNode root = jsonMapper.readTree(json);

        Set<String> actualKeys = new HashSet<>();
        root.propertyNames().forEach(actualKeys::add);

        assertThat(actualKeys).isEqualTo(EXACT_EIGHT_ALLOWED_KEYS);
        assertThat(json).doesNotContain(
                "docNumber", "doc_number", "aadhaar", "passport",
                "phone", "emergencyContact", "docBlindIndex", "safePin", "distressPin"
        );
    }
}
