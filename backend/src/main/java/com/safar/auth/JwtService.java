package com.safar.auth;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

@Service
public class JwtService {

    private final SecretKey signingKey;
    private final Duration expiryDuration;

    public JwtService(
            @Value("${safar.jwt.secret}") String secret,
            @Value("${safar.jwt.expiry-hours:8}") long expiryHours
    ) {
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            throw new IllegalArgumentException("safar.jwt.secret must be at least 32 UTF-8 bytes for HS256");
        }
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
        this.expiryDuration = Duration.ofHours(expiryHours);
    }

    public IssuedToken issueToken(User user) {
        Instant now = Instant.now();
        Instant expiresAt = now.plus(expiryDuration);

        JwtBuilder builder = Jwts.builder()
                .subject(user.getUsername())
                .claim("uid", user.getId().toString())
                .claim("role", user.getRole().name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt));

        if (user.getSubRole() != null && !user.getSubRole().isBlank()) {
            builder.claim("subRole", user.getSubRole());
        }

        String jwt = builder.signWith(signingKey, Jwts.SIG.HS256).compact();
        return new IssuedToken(jwt, expiresAt);
    }

    public AuthPrincipal parseToken(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        UUID userId = UUID.fromString(claims.get("uid", String.class));
        Role role = Role.valueOf(claims.get("role", String.class));
        String subRole = claims.get("subRole", String.class);
        Instant expiresAt = claims.getExpiration().toInstant();

        return new AuthPrincipal(userId, claims.getSubject(), role, subRole, expiresAt);
    }

    public record IssuedToken(String token, Instant expiresAt) {
    }
}
