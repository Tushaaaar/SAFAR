package com.safar.billing;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class RazorpayWebhookController {

    private final RazorpayWebhookService razorpayWebhookService;

    public RazorpayWebhookController(RazorpayWebhookService razorpayWebhookService) {
        this.razorpayWebhookService = razorpayWebhookService;
    }

    @PostMapping("/api/payments/razorpay/webhook")
    public Map<String, String> receiveWebhook(
            @RequestBody String rawBody,
            @RequestHeader(value = "X-Razorpay-Signature", required = false) String signatureHeader
    ) {
        return razorpayWebhookService.handleWebhook(rawBody, signatureHeader);
    }
}
