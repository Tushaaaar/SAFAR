package com.safar.touristid;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record IssueTouristRequest(
        @NotBlank @Size(max = 120) String fullName,
        @NotBlank @Pattern(regexp = "^[A-Za-z]{2}$", message = "nationality must be a 2-letter ISO code") String nationality,
        @NotBlank @Size(max = 16) String docType,
        @NotBlank @Size(max = 64) String docNumber,
        @NotBlank @Size(max = 24) String phone,
        @Size(max = 24) String emergencyContact,
        @Min(1) @Max(365) Integer validDays,
        @Pattern(regexp = "^\\d{4,6}$", message = "safePin must be 4 to 6 digits") String safePin,
        @Pattern(regexp = "^\\d{4,6}$", message = "distressPin must be 4 to 6 digits") String distressPin,
        Boolean trackingConsent,
        @Size(max = 64) String username,
        @Size(min = 6, max = 64) String password
) {
}
