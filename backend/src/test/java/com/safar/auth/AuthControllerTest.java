package com.safar.auth;

import com.safar.touristid.TouristProfile;
import com.safar.touristid.TouristProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(AuthControllerTest.RbacProbeTestConfig.class)
@Transactional
class AuthControllerTest {

    private static final Pattern TOKEN_PATTERN = Pattern.compile("\"token\"\\s*:\\s*\"([^\"]+)\"");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TouristProfileRepository touristProfileRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private UserStatusCache userStatusCache;

    private User touristUser;
    private TouristProfile touristProfile;

    @TestConfiguration
    static class RbacProbeTestConfig {
        @RestController
        static class RbacProbeController {
            @GetMapping("/api/safety/rbac-probe")
            Map<String, String> safetyProbe() {
                return Map.of("zone", "SAFETY");
            }

            @GetMapping("/api/operator/rbac-probe")
            Map<String, String> operatorProbe() {
                return Map.of("zone", "OPERATOR");
            }

            @GetMapping("/api/tourist/rbac-probe")
            Map<String, String> touristProbe() {
                return Map.of("zone", "TOURIST");
            }
        }
    }

    @BeforeEach
    void setUpSeedFixtures() {
        ensureUser("11111111-1111-1111-1111-111111111101", "booth1", Role.SAFETY, "BOOTH");
        ensureUser("11111111-1111-1111-1111-111111111103", "hotel1", Role.OPERATOR, "HOTEL");
        this.touristUser = ensureUser("11111111-1111-1111-1111-111111111105", "tourist1", Role.TOURIST, null);
        this.touristProfile = touristProfileRepository.findByTouristCode("SAFAR-2026-0001")
                .orElseGet(() -> touristProfileRepository.save(new TouristProfile(
                        UUID.fromString("22222222-2222-2222-2222-222222222201"),
                        touristUser.getId(),
                        "SAFAR-2026-0001",
                        "Emily Watson",
                        "GB",
                        true,
                        "PASSPORT",
                        "encrypted-seed-passport",
                        "c".repeat(64),
                        null,
                        "+447700900123",
                        "+447700900999",
                        passwordEncoder.encode("1234"),
                        passwordEncoder.encode("9999"),
                        true,
                        Instant.now(),
                        "ACTIVE",
                        Instant.parse("2027-12-31T23:59:59Z"),
                        "d".repeat(64),
                        "PENDING",
                        null
                )));
    }

    private User ensureUser(String fallbackId, String username, Role role, String subRole) {
        User u = userRepository.findByUsername(username).orElseGet(() ->
                userRepository.save(new User(
                        UUID.fromString(fallbackId),
                        username,
                        passwordEncoder.encode("Safar@123"),
                        role,
                        subRole,
                        true
                ))
        );
        userStatusCache.evict(u.getId());
        return u;
    }

    private String loginAndExtractToken(String username, String password, String remoteIp) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .with(req -> {
                            req.setRemoteAddr(remoteIp);
                            return req;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.username").value(username))
                .andReturn();

        Matcher m = TOKEN_PATTERN.matcher(result.getResponse().getContentAsString());
        assertThat(m.find()).isTrue();
        return m.group(1);
    }

    @Test
    void actuatorHealthAndOpenApiDocsArePublic() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk());
    }

    @Test
    void allThreeRolesCanLoginAndFetchCurrentIdentity() throws Exception {
        String boothToken = loginAndExtractToken("booth1", "Safar@123", "10.10.0.1");
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + boothToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("booth1"))
                .andExpect(jsonPath("$.role").value("SAFETY"))
                .andExpect(jsonPath("$.subRole").value("BOOTH"));

        String hotelToken = loginAndExtractToken("hotel1", "Safar@123", "10.10.0.2");
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + hotelToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("hotel1"))
                .andExpect(jsonPath("$.role").value("OPERATOR"))
                .andExpect(jsonPath("$.subRole").value("HOTEL"));

        String touristToken = loginAndExtractToken("tourist1", "Safar@123", "10.10.0.3");
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + touristToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("tourist1"))
                .andExpect(jsonPath("$.role").value("TOURIST"))
                .andExpect(jsonPath("$.touristCode").value("SAFAR-2026-0001"));
    }

    @Test
    void badPasswordAndMissingTokenReturn401UniformError() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .with(req -> {
                            req.setRemoteAddr("10.10.1.1");
                            return req;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"booth1\",\"password\":\"WrongPass!\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.code").isNotEmpty())
                .andExpect(jsonPath("$.message").isNotEmpty());

        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void crossRoleAccessReturns403WhileAuthorizedRoleReturns200() throws Exception {
        String boothToken = loginAndExtractToken("booth1", "Safar@123", "10.10.2.1");
        String hotelToken = loginAndExtractToken("hotel1", "Safar@123", "10.10.2.2");
        String touristToken = loginAndExtractToken("tourist1", "Safar@123", "10.10.2.3");

        mockMvc.perform(get("/api/safety/rbac-probe").header("Authorization", "Bearer " + boothToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/safety/rbac-probe").header("Authorization", "Bearer " + hotelToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(get("/api/operator/rbac-probe").header("Authorization", "Bearer " + hotelToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/operator/rbac-probe").header("Authorization", "Bearer " + touristToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(get("/api/tourist/rbac-probe").header("Authorization", "Bearer " + touristToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/tourist/rbac-probe").header("Authorization", "Bearer " + boothToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void eleventhLoginWithinMinuteFromSameIpReturns429() throws Exception {
        String bruteForceIp = "10.99.88.77";
        for (int i = 1; i <= 10; i++) {
            mockMvc.perform(post("/api/auth/login")
                            .with(req -> {
                                req.setRemoteAddr(bruteForceIp);
                                return req;
                            })
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\":\"booth1\",\"password\":\"WrongPass!\"}"))
                    .andExpect(status().isUnauthorized());
        }

        mockMvc.perform(post("/api/auth/login")
                        .with(req -> {
                            req.setRemoteAddr(bruteForceIp);
                            return req;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"booth1\",\"password\":\"Safar@123\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.code").value("RATE_LIMIT_EXCEEDED"));
    }

    @Test
    void markingTouristLostAndEvictingCacheImmediatelyBlocksExistingJwt() throws Exception {
        String touristToken = loginAndExtractToken("tourist1", "Safar@123", "10.10.3.1");

        mockMvc.perform(get("/api/tourist/rbac-probe").header("Authorization", "Bearer " + touristToken))
                .andExpect(status().isOk());

        touristProfile.setStatus("LOST");
        touristProfileRepository.saveAndFlush(touristProfile);
        userStatusCache.evict(touristUser.getId());

        mockMvc.perform(get("/api/tourist/rbac-probe").header("Authorization", "Bearer " + touristToken))
                .andExpect(status().isUnauthorized());
    }
}
