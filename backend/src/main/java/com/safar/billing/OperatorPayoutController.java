package com.safar.billing;

import com.safar.auth.AuthPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/operator/payouts")
public class OperatorPayoutController {

    private final RevenueService revenueService;

    public OperatorPayoutController(RevenueService revenueService) {
        this.revenueService = revenueService;
    }

    @GetMapping
    public OperatorPayoutDashboardDto getMyPayouts(@AuthenticationPrincipal AuthPrincipal principal) {
        UUID userId = principal != null ? principal.userId() : UUID.fromString("00000000-0000-0000-0000-000000000000");
        return revenueService.getOperatorPayoutDashboard(userId);
    }
}
