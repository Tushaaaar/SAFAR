package com.safar.operator;

import java.time.Instant;

public record Form3Response(
        String touristCode,
        String fullName,
        String nationality,
        boolean foreignNational,
        String verifiedDocType,
        String verificationAuditRef,
        String hotelName,
        String hotelCity,
        String hotelGstin,
        Instant checkedInAt,
        Instant reportDeadline,
        boolean withinStatutoryWindow
) {
}
