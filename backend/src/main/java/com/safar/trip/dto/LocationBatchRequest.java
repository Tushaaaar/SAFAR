package com.safar.trip.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

public record LocationBatchRequest(
    @NotEmpty(message = "pings must not be empty")
    @Size(max = 50, message = "maximum 50 pings per batch")
    List<@Valid LocationPingRequest> pings
) {}
