package com.safar.marketplace;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateListingRequest(
        @NotBlank @Size(max = 140) String title,
        @NotBlank @Size(max = 20) String category,
        @Size(max = 1000) String description,
        @Min(100) long pricePaise,
        String defaultRouteJson,
        Double lat,
        Double lng
) {
}
