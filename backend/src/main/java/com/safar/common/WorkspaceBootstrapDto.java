package com.safar.common;

import com.safar.marketplace.OperatorOrgSummaryView;

import java.util.List;
import java.util.Map;

public record WorkspaceBootstrapDto(
        String persona,
        String theme,
        String workspaceTitle,
        String workspaceSubtitle,
        String homeRoute,
        List<NavItemDto> allowedRoutes,
        String defaultVerifyAction,
        List<String> allowedListingCategories,
        OperatorOrgSummaryView organization,
        Map<String, Object> metrics
) {
    public record NavItemDto(
            String to,
            String label,
            String badge
    ) {
    }
}
