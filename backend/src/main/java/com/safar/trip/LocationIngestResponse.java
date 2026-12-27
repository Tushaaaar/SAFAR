package com.safar.trip;

import java.time.Instant;

public record LocationIngestResponse(
        int received,
        int accepted,
        int duplicatesIgnored,
        Instant latestRecordedAt
) {
}
