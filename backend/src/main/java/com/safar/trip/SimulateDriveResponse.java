package com.safar.trip;

import java.time.Instant;
import java.util.UUID;

public record SimulateDriveResponse(
        UUID tripId,
        int pingsIngested,
        Instant latestRecordedAt,
        String scenario
) {
}
