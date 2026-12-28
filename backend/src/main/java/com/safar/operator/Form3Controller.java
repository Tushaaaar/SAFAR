package com.safar.operator;

import com.safar.auth.AuthPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/operator/form3")
public class Form3Controller {

    private static final UUID ANONYMOUS_OPERATOR_ID = UUID.fromString("00000000-0000-0000-0000-000000000000");

    private final Form3Service form3Service;

    public Form3Controller(Form3Service form3Service) {
        this.form3Service = form3Service;
    }

    @GetMapping("/{touristCode}")
    public Form3Response getForm3(@PathVariable("touristCode") String touristCode,
                                  @AuthenticationPrincipal AuthPrincipal principal) {
        UUID operatorId = principal != null ? principal.userId() : ANONYMOUS_OPERATOR_ID;
        return form3Service.generateForm3(touristCode, operatorId);
    }
}
