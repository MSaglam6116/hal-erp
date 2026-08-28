package com.halerp.backend.dashboard.api;

import com.halerp.backend.dashboard.api.dto.DashboardResponse;
import com.halerp.backend.dashboard.application.DashboardQueryService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {
    private final DashboardQueryService dashboardQueryService;
    public DashboardController(DashboardQueryService dashboardQueryService) {
        this.dashboardQueryService = dashboardQueryService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','SALES','RECEIVING','CASHIER') and @accessControl.branch(#branchId)")
    public DashboardResponse getDashboard(@RequestParam UUID branchId) {
        return dashboardQueryService.getDashboard(branchId);
    }
}
