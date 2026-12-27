package com.safar.billing;

public record CommissionQuote(
        String category,
        long grossPaise,
        int commissionBps,
        long commissionPaise,
        long gstPaise,
        long tcsPaise,
        long operatorNetPaise
) {
}
