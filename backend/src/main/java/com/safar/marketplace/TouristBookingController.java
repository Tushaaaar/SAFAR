package com.safar.marketplace;

import com.safar.auth.AuthPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/tourist/bookings")
public class TouristBookingController {

    private final MarketplaceService marketplaceService;

    public TouristBookingController(MarketplaceService marketplaceService) {
        this.marketplaceService = marketplaceService;
    }

    @GetMapping
    public List<BookingViewResponse> listMyBookings(@AuthenticationPrincipal AuthPrincipal principal) {
        UUID userId = principal != null ? principal.userId() : UUID.fromString("00000000-0000-0000-0000-000000000000");
        return marketplaceService.listTouristBookings(userId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CreateBookingResponse createBooking(@Valid @RequestBody CreateBookingRequest request,
                                               @AuthenticationPrincipal AuthPrincipal principal) {
        UUID userId = principal != null ? principal.userId() : UUID.fromString("00000000-0000-0000-0000-000000000000");
        return marketplaceService.createBooking(userId, request);
    }

    @PostMapping("/{bookingId}/verify-payment")
    public VerifyPaymentResponse verifyPayment(@PathVariable("bookingId") UUID bookingId,
                                               @Valid @RequestBody VerifyPaymentRequest request,
                                               @AuthenticationPrincipal AuthPrincipal principal) {
        UUID userId = principal != null ? principal.userId() : UUID.fromString("00000000-0000-0000-0000-000000000000");
        return marketplaceService.verifyBookingPayment(userId, bookingId, request);
    }
}
