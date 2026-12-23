package com.safar.operator;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class OperatorVerifyControllerTest {

    private static final Set<String> WHITELISTED_KEYS = Set.of(
            "valid",
            "reason",
            "touristCode",
            "fullName",
            "photoUrl",
            "status",
            "expiresAt",
            "verificationMethod"
    );

    private static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();

    @Autowired
    private MockMvc mockMvc;

    @Test
    @WithMockUser(username = "hotel1", roles = "OPERATOR")
    void getVerifyReturnsValidMaskedCardForSeedTouristCode() throws Exception {
        mockMvc.perform(get("/api/operator/verify/SAFAR-2026-0001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.reason").value("OK"))
                .andExpect(jsonPath("$.touristCode").value("SAFAR-2026-0001"))
                .andExpect(jsonPath("$.fullName").isNotEmpty())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.expiresAt").isNotEmpty())
                .andExpect(jsonPath("$.verificationMethod").value("MANUAL_CODE"));
    }

    @Test
    @WithMockUser(username = "hotel1", roles = "OPERATOR")
    void getVerifyReturnsBlockedNotFoundForUnknownCode() throws Exception {
        mockMvc.perform(get("/api/operator/verify/SAFAR-2026-9999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(false))
                .andExpect(jsonPath("$.reason").value("NOT_FOUND"))
                .andExpect(jsonPath("$.touristCode").value("SAFAR-2026-9999"))
                .andExpect(jsonPath("$.status").value("UNKNOWN"))
                .andExpect(jsonPath("$.verificationMethod").value("MANUAL_CODE"));
    }

    @Test
    @WithMockUser(username = "hotel1", roles = "OPERATOR")
    void postVerifySupportsSignedQrPayloadAndManualCode() throws Exception {
        mockMvc.perform(post("/api/operator/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"qrPayload\":\"SAFAR-2026-0001.1830297599.demo-hmac\",\"actionType\":\"HOTEL_CHECKIN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.reason").value("OK"))
                .andExpect(jsonPath("$.touristCode").value("SAFAR-2026-0001"))
                .andExpect(jsonPath("$.verificationMethod").value("QR_SIGNED"));

        mockMvc.perform(post("/api/operator/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"touristCode\":\"UNKNOWN-CODE\",\"actionType\":\"CAB_BOARDING\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(false))
                .andExpect(jsonPath("$.reason").value("NOT_FOUND"))
                .andExpect(jsonPath("$.verificationMethod").value("MANUAL_CODE"));
    }

    @Test
    void verifyRejectsUnauthenticatedRequestsWith401() throws Exception {
        mockMvc.perform(get("/api/operator/verify/SAFAR-2026-0001"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "booth1", roles = "SAFETY")
    void verifyRejectsNonOperatorRolesWith403() throws Exception {
        mockMvc.perform(get("/api/operator/verify/SAFAR-2026-0001"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "hotel1", roles = "OPERATOR")
    void responseJsonStrictlyEnforcesZeroPiiEightFieldWhitelist() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/operator/verify/SAFAR-2026-0001"))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode tree = JSON_MAPPER.readTree(result.getResponse().getContentAsString());
        assertThat(tree.propertyNames())
                .as("SEC-1 Zero-PII whitelist must contain only the 8 masked fields")
                .containsExactlyInAnyOrderElementsOf(WHITELISTED_KEYS)
                .doesNotContain("docNumber", "aadhaar", "passport", "phone", "emergencyContact", "docBlindIndex", "safePin");
    }
}
