package com.safar.incident;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record PinAckRequest(
        @NotBlank @Pattern(regexp = "^\\d{4,6}$", message = "PIN must be 4 to 6 digits") String pin
) {
}
