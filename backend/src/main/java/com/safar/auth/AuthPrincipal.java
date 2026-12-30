package com.safar.auth;

import java.security.Principal;
import java.time.Instant;
import java.util.UUID;

public record AuthPrincipal(
        UUID userId,
        String username,
        Role role,
        String subRole,
        Instant expiresAt
) implements Principal {

    @Override
    public String getName() {
        return username;
    }
}
