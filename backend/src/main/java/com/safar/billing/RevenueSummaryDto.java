package com.safar.billing;

public record RevenueSummaryDto(
        long totalGmvPaise,
        long totalSafarCommissionPaise,
        long totalGstPaise,
        long totalTcsPaise,
        long totalOperatorNetPaise,
        long escrowHeldNetPaise,
        long releasedOperatorNetPaise,
        long onHoldSafetyNetPaise,
        long totalDebitPaise,
        long totalCreditPaise,
        boolean ledgerBalanced,
        int settlementCount
) {
}
