package com.safar.operator;

import com.safar.auth.AuthPrincipal;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/tourist/otps")
public class TouristOtpController {

    private final OtpService otpService;

    public TouristOtpController(OtpService otpService) {
        this.otpService = otpService;
    }

    @GetMapping("/active")
    public ResponseEntity<TouristActiveOtpResponse> getActiveOtp(
            @AuthenticationPrincipal AuthPrincipal principal,
            @RequestParam(value = "touristCode", required = false) String touristCode
    ) {
        UUID userId = principal != null ? principal.userId() : null;
        return otpService.getActiveOtpForTourist(userId, touristCode)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }
}
