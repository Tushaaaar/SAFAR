package com.safar.touristid;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record UpdatePinsRequest(
        @NotBlank String currentSafePin,
        @NotBlank @Pattern(regexp = "^\\d{4,6}$", message = "newSafePin must be 4 to 6 digits") String newSafePin,
        @NotBlank @Pattern(regexp = "^\\d{4,6}$", message = "newDistressPin must be 4 to 6 digits") String newDistressPin
) {
}
