package com.safar.blockchain;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/safety/blockchain")
public class BlockchainAuditController {

    private final BlockchainAuditService blockchainAuditService;

    public BlockchainAuditController(BlockchainAuditService blockchainAuditService) {
        this.blockchainAuditService = blockchainAuditService;
    }

    @GetMapping("/verify/{touristCode}")
    public BlockchainAuditDto verifyTouristIntegrity(@PathVariable("touristCode") String touristCode) {
        return blockchainAuditService.auditTourist(touristCode);
    }
}
