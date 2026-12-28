package com.safar.incident;

import java.util.UUID;

public record OfficerPinVerifyResponse(
        UUID incidentId,
        String result,
        String incidentStatus,
        boolean pinLocked,
        int attemptsUsed,
        String coercionScriptWarning
) {
}
