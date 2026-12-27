package com.safar.trip;

import com.safar.auth.AuthPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/tourist")
public class LocationController {

    private final LocationIngestionService locationIngestionService;

    public LocationController(LocationIngestionService locationIngestionService) {
        this.locationIngestionService = locationIngestionService;
    }

    @PostMapping("/locations")
    public LocationIngestResponse uploadLocations(@Valid @RequestBody LocationBatchRequest request,
                                                  @AuthenticationPrincipal AuthPrincipal principal) {
        UUID userId = principal != null ? principal.userId() : UUID.fromString("00000000-0000-0000-0000-000000000000");
        return locationIngestionService.ingestBatch(userId, request);
    }
}
