package com.safar.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final UserStatusCache userStatusCache;
    private final RevokedTokenService revokedTokenService;
    private final boolean secureCookie;
    private final String cookieSameSite;

    @Autowired
    public AuthController(UserRepository userRepository,
                          PasswordEncoder passwordEncoder,
                          JwtService jwtService,
                          UserStatusCache userStatusCache,
                          ObjectProvider<RevokedTokenService> revokedTokenServiceProvider,
                          Environment environment,
                          @Value("${safar.auth.cookie-same-site:Strict}") String cookieSameSite) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.userStatusCache = userStatusCache;
        this.revokedTokenService = revokedTokenServiceProvider != null
                ? revokedTokenServiceProvider.getIfAvailable(() -> RevokedTokenService.FALLBACK)
                : RevokedTokenService.FALLBACK;
        this.secureCookie = environment != null
                && Arrays.asList(environment.getActiveProfiles()).contains("prod");
        this.cookieSameSite = (cookieSameSite != null && !cookieSameSite.isBlank()) ? cookieSameSite.trim() : "Strict";
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request, HttpServletResponse response) {
        User user = userRepository.findByUsername(request.username().trim())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password"));

        if (!user.isActive() || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password");
        }

        if (!userStatusCache.isUserActiveAndPermitted(user.getId(), user.getRole())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Account or Digital Tourist ID is not active");
        }

        JwtService.IssuedToken issued = jwtService.issueToken(user);
        Duration maxAge = Duration.between(Instant.now(), issued.expiresAt());
        if (maxAge.isNegative() || maxAge.isZero()) {
            maxAge = Duration.ofHours(8);
        }
        ResponseCookie cookie = ResponseCookie.from(JwtAuthFilter.ACCESS_TOKEN_COOKIE, issued.token())
                .httpOnly(true)
                .secure(secureCookie || "None".equalsIgnoreCase(cookieSameSite))
                .path("/")
                .sameSite(cookieSameSite)
                .maxAge(maxAge)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());

        return new LoginResponse(
                issued.token(),
                user.getId(),
                user.getUsername(),
                user.getRole().name(),
                user.getSubRole(),
                issued.expiresAt()
        );
    }

    @PostMapping("/logout")
    public Map<String, String> logout(@AuthenticationPrincipal AuthPrincipal principal,
                                      HttpServletRequest request,
                                      HttpServletResponse response) {
        String rawToken = JwtAuthFilter.extractRawToken(request);
        if (rawToken != null && !rawToken.isBlank()) {
            Instant exp = principal != null && principal.expiresAt() != null
                    ? principal.expiresAt()
                    : Instant.now().plus(Duration.ofHours(8));
            revokedTokenService.revokeToken(rawToken, exp);
        }
        ResponseCookie cleared = ResponseCookie.from(JwtAuthFilter.ACCESS_TOKEN_COOKIE, "")
                .httpOnly(true)
                .secure(secureCookie || "None".equalsIgnoreCase(cookieSameSite))
                .path("/")
                .sameSite(cookieSameSite)
                .maxAge(0)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cleared.toString());
        return Map.of("status", "LOGGED_OUT");
    }

    @GetMapping("/me")
    public MeResponse me(@AuthenticationPrincipal AuthPrincipal principal) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return new MeResponse(
                principal.userId(),
                principal.username(),
                principal.role().name(),
                principal.subRole(),
                principal.expiresAt()
        );
    }
}
