package com.safar.billing;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/safety/revenue")
public class RevenueController {

    private final RevenueService revenueService;

    public RevenueController(RevenueService revenueService) {
        this.revenueService = revenueService;
    }

    @GetMapping("/summary")
    public RevenueSummaryDto getSummary() {
        return revenueService.getRevenueSummary();
    }

    @GetMapping("/ledger")
    public List<LedgerEntryDto> getLedger() {
        return revenueService.listRecentLedgerEntries();
    }

    @GetMapping("/settlements")
    public List<SettlementDto> getSettlements() {
        return revenueService.listAllSettlements();
    }

    @GetMapping("/invoices/{bookingId}")
    public InvoiceDto getInvoice(@PathVariable("bookingId") UUID bookingId) {
        return revenueService.getInvoice(bookingId);
    }
}
