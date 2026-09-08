package com.halerp.backend.platform.api;

import com.halerp.backend.subscription.api.dto.*;
import com.halerp.backend.subscription.application.SubscriptionService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/platform")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class PlatformSubscriptionController {
    private final SubscriptionService service;

    public PlatformSubscriptionController(SubscriptionService service) { this.service = service; }

    @GetMapping("/subscriptions")
    public List<SubscriptionResponse> findAll() { return service.findAllPlatform(); }

    @GetMapping("/organizations/{organizationId}/subscription")
    public SubscriptionResponse find(@PathVariable UUID organizationId) {
        return service.findPlatform(organizationId);
    }

    @PostMapping("/organizations/{organizationId}/subscription")
    public ResponseEntity<SubscriptionResponse> create(@PathVariable UUID organizationId,
                                                        @Valid @RequestBody CreateSubscriptionRequest request) {
        SubscriptionResponse response = service.create(organizationId, request);
        return ResponseEntity.created(URI.create("/api/platform/organizations/" + organizationId + "/subscription"))
                .body(response);
    }

    @PostMapping("/organizations/{organizationId}/subscription/extend")
    public SubscriptionResponse extend(@PathVariable UUID organizationId,
                                       @Valid @RequestBody ExtendSubscriptionRequest request) {
        return service.extend(organizationId, request);
    }

    @PostMapping("/organizations/{organizationId}/subscription/product")
    public SubscriptionResponse changeProduct(@PathVariable UUID organizationId,
                                               @Valid @RequestBody ChangeSubscriptionProductRequest request) {
        return service.changeProduct(organizationId, request);
    }

    @GetMapping("/organizations/{organizationId}/subscription/events")
    public List<com.halerp.backend.subscription.domain.SubscriptionEvent> history(@PathVariable UUID organizationId) {
        return service.history(organizationId);
    }

    @PostMapping("/organizations/{organizationId}/subscription/suspend")
    public SubscriptionResponse suspend(@PathVariable UUID organizationId) { return service.suspend(organizationId); }

    @PostMapping("/organizations/{organizationId}/subscription/reactivate")
    public SubscriptionResponse reactivate(@PathVariable UUID organizationId) { return service.reactivate(organizationId); }

    @PostMapping("/organizations/{organizationId}/subscription/cancel")
    public SubscriptionResponse cancel(@PathVariable UUID organizationId) { return service.cancel(organizationId); }
}
