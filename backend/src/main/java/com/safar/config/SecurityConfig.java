package com.safar.config;

import com.safar.auth.JwtAuthFilter;
import com.safar.auth.LoginRateLimitFilter;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;
    private final LoginRateLimitFilter loginRateLimitFilter;
    private final Environment environment;
    private final String allowedOriginPatternsCsv;
    private final String jwtSecret;
    private final String aesKey;
    private final String blindSecret;
    private final String qrSecret;

    public SecurityConfig(
            JwtAuthFilter jwtAuthFilter,
            LoginRateLimitFilter loginRateLimitFilter,
            Environment environment,
            @Value("${safar.cors.allowed-origin-patterns:http://localhost:5173,http://127.0.0.1:5173,http://192.168.*.*:5173,https://*.trycloudflare.com}") String allowedOriginPatternsCsv,
            @Value("${safar.jwt.secret}") String jwtSecret,
            @Value("${safar.crypto.aes-key:safar-dev-only-aes256-key-32byte}") String aesKey,
            @Value("${safar.crypto.blind-index-secret:safar-dev-only-hmac-blind-idx-key}") String blindSecret,
            @Value("${safar.crypto.qr-hmac-secret:safar-dev-only-qr-hmac-secret-key}") String qrSecret
    ) {
        this.jwtAuthFilter = jwtAuthFilter;
        this.loginRateLimitFilter = loginRateLimitFilter;
        this.environment = environment;
        this.allowedOriginPatternsCsv = allowedOriginPatternsCsv;
        this.jwtSecret = jwtSecret;
        this.aesKey = aesKey;
        this.blindSecret = blindSecret;
        this.qrSecret = qrSecret;
    }

    @PostConstruct
    void failFastIfDefaultSecretsInProd() {
        boolean isProd = Arrays.asList(environment.getActiveProfiles()).contains("prod");
        if (isProd && (jwtSecret.contains("safar-dev-only")
                || aesKey.contains("safar-dev-only")
                || blindSecret.contains("safar-dev-only")
                || qrSecret.contains("safar-dev-only"))) {
            throw new IllegalStateException("SEC-2 violation: default safar-dev-only cryptographic secrets cannot run in prod profile");
        }
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public UserDetailsService userDetailsService() {
        return username -> {
            throw new UsernameNotFoundException("Stateless JWT auth only: " + username);
        };
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration cors = new CorsConfiguration();
        List<String> patterns = Arrays.stream(allowedOriginPatternsCsv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
        cors.setAllowedOriginPatterns(patterns);
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Request-Id", "X-Razorpay-Signature"));
        cors.setExposedHeaders(List.of("X-Request-Id"));
        cors.setAllowCredentials(true);
        cors.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cors);
        return source;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        boolean isProd = Arrays.asList(environment.getActiveProfiles()).contains("prod");

        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, e) -> {
                            res.setStatus(401);
                            res.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            res.getWriter().write("{\"status\":401,\"error\":\"UNAUTHORIZED\",\"message\":\"Authentication required\"}");
                        })
                        .accessDeniedHandler((req, res, e) -> {
                            res.setStatus(403);
                            res.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            res.getWriter().write("{\"status\":403,\"error\":\"FORBIDDEN\",\"message\":\"Insufficient role permissions\"}");
                        })
                )
                .authorizeHttpRequests(auth -> {
                    auth.requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll();
                    auth.requestMatchers("/actuator/health/**", "/actuator/info").permitAll();
                    auth.requestMatchers(HttpMethod.GET, "/api/marketplace/listings/**").permitAll();
                    auth.requestMatchers(HttpMethod.POST, "/api/payments/razorpay/webhook").permitAll();
                    auth.requestMatchers("/ws/**", "/ws-sockjs/**").permitAll();
                    if (!isProd) {
                        auth.requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html", "/api/dev/**").permitAll();
                    }
                    auth.requestMatchers("/api/auth/me", "/api/workspace/bootstrap", "/api/files/photos/**").authenticated();

                    // Strict Safety Sub-Role Isolation (BOOTH vs POLICE)
                    auth.requestMatchers(HttpMethod.GET, "/api/safety/booth/tourists/**").hasAnyAuthority("SUBROLE_BOOTH", "SUBROLE_POLICE");
                    auth.requestMatchers("/api/safety/booth/**").hasAuthority("SUBROLE_BOOTH");
                    auth.requestMatchers(
                            "/api/safety/incidents/**",
                            "/api/safety/trips/**",
                            "/api/safety/risk-zones/**",
                            "/api/safety/blockchain/**",
                            "/api/safety/anomaly/**",
                            "/api/safety/revenue/**"
                    ).hasAuthority("SUBROLE_POLICE");
                    auth.requestMatchers("/api/safety/**").hasRole("SAFETY");

                    // Strict Operator Sub-Role Isolation (HOTEL vs CAB vs BIKE)
                    auth.requestMatchers("/api/operator/form3/**").hasAuthority("SUBROLE_HOTEL");
                    auth.requestMatchers("/api/operator/trips/**").hasAuthority("SUBROLE_CAB");
                    auth.requestMatchers("/api/operator/otp/**").hasAuthority("SUBROLE_BIKE");
                    auth.requestMatchers("/api/operator/**").hasRole("OPERATOR");

                    auth.requestMatchers("/api/tourist/**").hasRole("TOURIST");
                    auth.anyRequest().authenticated();
                })
                .addFilterBefore(loginRateLimitFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
