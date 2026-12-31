package com.safar.marketplace;

import java.util.UUID;

public record OperatorOrgSummaryView(
        UUID orgId,
        String orgName,
        String category,
        String city,
        String gstin,
        boolean verifiedBadge
) {
}
