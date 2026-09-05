package com.halerp.backend.subscription.api;

import com.halerp.backend.subscription.api.dto.SubscriptionResponse;
import com.halerp.backend.subscription.application.SubscriptionService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/subscription/status")
@PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','SALES','RECEIVING','CASHIER')")
public class OrganizationSubscriptionController {
    private final SubscriptionService service;

    public OrganizationSubscriptionController(SubscriptionService service) { this.service = service; }

    @GetMapping
    public SubscriptionResponse current() { return service.current(); }
}
