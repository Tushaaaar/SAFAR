package com.safar.auth;

import com.safar.common.GlobalExceptionHandler;
import com.safar.config.SecurityConfig;
import com.safar.touristid.TouristProfileRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AuthController.class)
@AutoConfigureMockMvc
@Import({
        SecurityConfig.class,
        JwtService.class,
        JwtAuthFilter.class,
        RevokedTokenService.class,
        UserStatusCache.class,
        LoginRateLimitFilter.class,
        GlobalExceptionHandler.class,
        CookieLogoutAndErrorSanitizerTest.ExplodingProbeController.class
})
class CookieLogoutAndErrorSanitizerTest {

    private static final UUID POLICE_ID = UUID.fromString("11111111-1111-1111-1111-111111111102");
    private static final String BCRYPT_SAFAR_123 = "$2a$10$kbOR4EjaOwvjXg4WuJ5CK.JvdgSF8PQoF4vw3c/OsEt.V0GnAx5z.";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private LoginRateLimitFilter loginRateLimitFilter;

    @Autowired
    private UserStatusCache userStatusCache;

    @Autowired
    private RevokedTokenService revokedTokenService;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private TouristProfileRepository touristProfileRepository;

    @BeforeEach
    void setUp() {
        loginRateLimitFilter.resetAll();
        userStatusCache.clearAll();
        revokedTokenService.clearAll();
    }

    @Test
    void setsHttpOnlyCookieEnforcesCsrfHeaderAndImmediatelyRevokesTokenOnLogout() throws Exception {
        User police = new User(POLICE_ID, "police1", BCRYPT_SAFAR_123, Role.SAFETY, "POLICE", true);
        when(userRepository.findByUsername("police1")).thenReturn(Optional.of(police));
        when(userRepository.findById(POLICE_ID)).thenReturn(Optional.of(police));

        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"police1\",\"password\":\"Safar@123\"}"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("safar_access_token=")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("HttpOnly")))
                .andReturn();

        Cookie sessionCookie = loginRes.getResponse().getCookie("safar_access_token");
        assertThat(sessionCookie).isNotNull();
        String rawJwt = sessionCookie.getValue();
        assertThat(rawJwt).isNotBlank();

        // GET /api/auth/me works purely from the HttpOnly cookie without Authorization header
        mockMvc.perform(get("/api/auth/me").cookie(sessionCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("police1"));

        // Cookie-authenticated POST without X-Requested-With: SAFAR-Web is blocked as CSRF (403)
        mockMvc.perform(post("/api/auth/logout").cookie(sessionCookie))
                .andExpect(status().isForbidden());

        // Cookie-authenticated POST with X-Requested-With: SAFAR-Web revokes token and clears cookie
        mockMvc.perform(post("/api/auth/logout")
                        .cookie(sessionCookie)
                        .header("X-Requested-With", "SAFAR-Web"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")));

        // Both cookie AND Bearer replay of the logged-out JWT are now immediately rejected (401)
        mockMvc.perform(get("/api/auth/me").cookie(sessionCookie))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + rawJwt))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void sanitizesUnexpectedInternalExceptionsWithoutLeakingSqlOrStackDetails() throws Exception {
        User police = new User(POLICE_ID, "police1", BCRYPT_SAFAR_123, Role.SAFETY, "POLICE", true);
        when(userRepository.findByUsername("police1")).thenReturn(Optional.of(police));
        when(userRepository.findById(POLICE_ID)).thenReturn(Optional.of(police));

        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"police1\",\"password\":\"Safar@123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        Cookie sessionCookie = loginRes.getResponse().getCookie("safar_access_token");

        mockMvc.perform(get("/api/safety/explode").cookie(sessionCookie))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.error").value("INTERNAL_SERVER_ERROR"))
                .andExpect(content().string(not(containsString("secret_table"))));
    }

    @TestConfiguration
    @RestController
    static class ExplodingProbeController {
        @GetMapping("/api/safety/explode")
        Map<String, Object> explode() {
            throw new RuntimeException("PSQLException: SELECT doc_number_encrypted FROM secret_table");
        }
    }
}
