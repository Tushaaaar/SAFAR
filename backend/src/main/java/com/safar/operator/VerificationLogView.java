package com.safar.operator;

import java.time.Instant;
import java.util.UUID;

public record VerificationLogView(
        UUID id,
        String scannedCode,
        String actionType,
        String verificationMethod,
        boolean resultValid,
        String failureReason,
        boolean otpVerified,
        Instant verifiedAt
) {
}
