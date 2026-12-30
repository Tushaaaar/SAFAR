package com.safar.touristid;

import jakarta.validation.constraints.NotNull;

public record UpdateConsentRequest(
        @NotNull Boolean trackingConsent
) {
}
