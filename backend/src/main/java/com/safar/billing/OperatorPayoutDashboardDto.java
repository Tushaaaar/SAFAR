package com.safar.billing;

import java.util.List;
import java.util.UUID;

public record OperatorPayoutDashboardDto(
        UUID orgId,
        long escrowHeldNetPaise,
        long releasedNetPaise,
        long onHoldSafetyNetPaise,
        List<SettlementDto> settlements
) {
}
