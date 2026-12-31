package com.safar.common;

import com.safar.auth.AuthPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/workspace")
public class WorkspaceBootstrapController {

    private final WorkspaceBootstrapService workspaceBootstrapService;

    public WorkspaceBootstrapController(WorkspaceBootstrapService workspaceBootstrapService) {
        this.workspaceBootstrapService = workspaceBootstrapService;
    }

    @GetMapping("/bootstrap")
    public WorkspaceBootstrapDto getWorkspaceBootstrap(@AuthenticationPrincipal AuthPrincipal principal) {
        return workspaceBootstrapService.bootstrapFor(principal);
    }
}
