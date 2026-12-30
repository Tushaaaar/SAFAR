package com.safar.anomaly;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record AnomalyAssessmentDto(
        UUID touristId,
        String touristCode,
        int safetyScore,
        String riskBand,
        String engine,
        Map<String, Object> factors,
        Instant computedAt
) {
}
