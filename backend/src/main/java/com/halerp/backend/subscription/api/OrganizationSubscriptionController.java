package com.halerp.backend.subscription.api;

import com.halerp.backend.subscription.api.dto.SubscriptionResponse;
import com.halerp.backend.subscription.api.dto.TenantSubscriptionOverviewResponse;
import com.halerp.backend.subscription.application.SubscriptionService;
import com.halerp.backend.subscription.application.TenantSubscriptionQueryService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/subscription")
@PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','SALES','RECEIVING','CASHIER')")
public class OrganizationSubscriptionController {
    private final SubscriptionService service;
    private final TenantSubscriptionQueryService tenantQuery;

    public OrganizationSubscriptionController(SubscriptionService service,
                                              TenantSubscriptionQueryService tenantQuery) {
        this.service = service;
        this.tenantQuery = tenantQuery;
    }

    @GetMapping("/status")
    public SubscriptionResponse current() { return service.current(); }

    @GetMapping("/overview")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER')")
    public TenantSubscriptionOverviewResponse overview() { return tenantQuery.overview(); }
}
