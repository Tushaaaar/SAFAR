package com.safar.auth;

import java.time.Instant;
import java.util.UUID;

public record MeResponse(
        UUID userId,
        String username,
        String role,
        String subRole,
        Instant expiresAt
) {
}
