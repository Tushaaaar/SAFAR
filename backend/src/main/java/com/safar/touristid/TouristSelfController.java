package com.safar.touristid;

import com.safar.auth.AuthPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/tourist")
public class TouristSelfController {

    private final TouristSelfService touristSelfService;

    public TouristSelfController(TouristSelfService touristSelfService) {
        this.touristSelfService = touristSelfService;
    }

    @GetMapping("/id")
    public TouristSelfProfileResponse getOwnId(@AuthenticationPrincipal AuthPrincipal principal) {
        UUID userId = principal != null ? principal.userId() : UUID.fromString("00000000-0000-0000-0000-000000000000");
        return touristSelfService.getSelfProfile(userId);
    }

    @PatchMapping("/consent")
    public TouristSelfProfileResponse updateConsent(@Valid @RequestBody UpdateConsentRequest request,
                                                    @AuthenticationPrincipal AuthPrincipal principal) {
        UUID userId = principal != null ? principal.userId() : UUID.fromString("00000000-0000-0000-0000-000000000000");
        return touristSelfService.updateConsent(userId, request);
    }

    @PutMapping("/pins")
    public Map<String, Object> updatePins(@Valid @RequestBody UpdatePinsRequest request,
                                          @AuthenticationPrincipal AuthPrincipal principal) {
        UUID userId = principal != null ? principal.userId() : UUID.fromString("00000000-0000-0000-0000-000000000000");
        return touristSelfService.updatePins(userId, request);
    }
}
