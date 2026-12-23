package com.safar.auth;

import java.util.UUID;

public record MeResponse(
        UUID userId,
        String username,
        String role,
        String subRole,
        String touristCode
) {
}
