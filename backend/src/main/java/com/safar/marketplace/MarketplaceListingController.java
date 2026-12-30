package com.safar.marketplace;

import com.safar.auth.AuthPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
public class MarketplaceListingController {

    private final MarketplaceService marketplaceService;

    public MarketplaceListingController(MarketplaceService marketplaceService) {
        this.marketplaceService = marketplaceService;
    }

    @GetMapping("/api/marketplace/listings")
    public List<ListingResponse> listPublicListings(
            @RequestParam(value = "category", required = false) String category
    ) {
        return marketplaceService.listPublicListings(category);
    }

    @GetMapping("/api/operator/listings")
    public List<ListingResponse> listOperatorListings(@AuthenticationPrincipal AuthPrincipal principal) {
        UUID operatorId = principal != null ? principal.userId() : UUID.fromString("00000000-0000-0000-0000-000000000000");
        return marketplaceService.listOperatorListings(operatorId);
    }

    @PostMapping("/api/operator/listings")
    @ResponseStatus(HttpStatus.CREATED)
    public ListingResponse createOperatorListing(@Valid @RequestBody CreateListingRequest request,
                                                 @AuthenticationPrincipal AuthPrincipal principal) {
        UUID operatorId = principal != null ? principal.userId() : UUID.fromString("00000000-0000-0000-0000-000000000000");
        return marketplaceService.createOperatorListing(operatorId, request);
    }

    @GetMapping("/api/operator/bookings")
    public List<BookingViewResponse> listOperatorBookings(
            @RequestParam(value = "status", required = false) String status,
            @AuthenticationPrincipal AuthPrincipal principal
    ) {
        UUID operatorId = principal != null ? principal.userId() : UUID.fromString("00000000-0000-0000-0000-000000000000");
        return marketplaceService.listOperatorBookings(operatorId, status);
    }
}
