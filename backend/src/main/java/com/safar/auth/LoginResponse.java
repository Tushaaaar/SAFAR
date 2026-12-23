package com.safar.auth;

import java.time.Instant;

public record LoginResponse(
        String token,
        Instant expiresAt,
        String role,
        String subRole,
        String username
) {
}
