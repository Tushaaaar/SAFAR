package com.safar.operator;

import com.safar.auth.AuthPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/operator")
public class OperatorVerifyController {

    private static final UUID ANONYMOUS_OPERATOR_ID = UUID.fromString("00000000-0000-0000-0000-000000000000");

    private final VerifyService verifyService;

    public OperatorVerifyController(VerifyService verifyService) {
        this.verifyService = verifyService;
    }

    @PostMapping("/verify")
    public VerifyTouristResponse verify(@Valid @RequestBody VerifyTouristRequest request,
                                        @AuthenticationPrincipal AuthPrincipal principal) {
        UUID operatorId = principal != null ? principal.userId() : ANONYMOUS_OPERATOR_ID;
        return verifyService.verify(request, operatorId);
    }

    @GetMapping("/verifications")
    public List<VerificationLogView> recentVerifications(@AuthenticationPrincipal AuthPrincipal principal) {
        UUID operatorId = principal != null ? principal.userId() : ANONYMOUS_OPERATOR_ID;
        return verifyService.listRecentForOperator(operatorId);
    }
}
