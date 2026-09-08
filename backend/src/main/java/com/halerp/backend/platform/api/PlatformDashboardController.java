package com.halerp.backend.platform.api;

import com.halerp.backend.platform.application.PlatformDashboardService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/platform/dashboard")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class PlatformDashboardController {
    private final PlatformDashboardService service;
    public PlatformDashboardController(PlatformDashboardService service) { this.service = service; }
    @GetMapping public PlatformDashboardService.DashboardResponse summary() { return service.summary(); }
}
