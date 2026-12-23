package com.safar.auth;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private final JwtService jwtService = new JwtService(
            "safar-dev-only-jwt-secret-replace-in-prod-32bytes",
            8
    );

    @Test
    void issuesValidHs256TokenAndParsesClaims() {
        UUID userId = UUID.randomUUID();
        User user = new User(userId, "booth1", "hashed", Role.SAFETY, "BOOTH", true);

        Instant before = Instant.now();
        JwtService.IssuedToken issued = jwtService.issueToken(user);

        assertThat(issued.token()).isNotBlank();
        assertThat(issued.expiresAt())
                .isAfter(before.plus(Duration.ofHours(7).plusMinutes(59)))
                .isBefore(Instant.now().plus(Duration.ofHours(8).plusMinutes(1)));

        AuthPrincipal principal = jwtService.parseToken(issued.token());
        assertThat(principal.userId()).isEqualTo(userId);
        assertThat(principal.username()).isEqualTo("booth1");
        assertThat(principal.role()).isEqualTo(Role.SAFETY);
        assertThat(principal.subRole()).isEqualTo("BOOTH");
    }

    @Test
    void rejectsTamperedTokenSignature() {
        User user = new User(UUID.randomUUID(), "hotel1", "hashed", Role.OPERATOR, "HOTEL", true);
        JwtService.IssuedToken issued = jwtService.issueToken(user);

        String tampered = issued.token().substring(0, issued.token().length() - 2) + "xx";
        assertThatThrownBy(() -> jwtService.parseToken(tampered))
                .isInstanceOf(RuntimeException.class);
    }
}
