package com.safar.auth;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    @Test
    void issuesAndParsesHs256JwtClaims() {
        JwtService jwtService = new JwtService("safar-dev-only-jwt-secret-replace-in-prod-32bytes", 8);
        UUID userId = UUID.fromString("11111111-1111-1111-1111-111111111101");
        User user = new User(userId, "booth1", "hash", Role.SAFETY, "BOOTH", true);

        JwtService.IssuedToken issued = jwtService.issueToken(user);
        AuthPrincipal principal = jwtService.parseToken(issued.token());

        assertThat(principal.userId()).isEqualTo(userId);
        assertThat(principal.username()).isEqualTo("booth1");
        assertThat(principal.role()).isEqualTo(Role.SAFETY);
        assertThat(principal.subRole()).isEqualTo("BOOTH");
        assertThat(principal.expiresAt()).isAfter(java.time.Instant.now());
    }

    @Test
    void rejectsShortSigningSecret() {
        assertThatThrownBy(() -> new JwtService("too-short-secret", 8))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
