package com.halerp.backend.hks.api;

import com.halerp.backend.hks.api.dto.HksKunyeResponse;
import com.halerp.backend.hks.application.HksKunyeService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hks")
@PreAuthorize("hasRole('ORG_ADMIN')")
public class HksKunyeController {
    private final HksKunyeService service;
    public HksKunyeController(HksKunyeService service) { this.service = service; }

    @PostMapping("/accounts/{accountId}/observations/{observationId}/kunyes/discover")
    public HksKunyeResponse discoverFromObservation(@PathVariable UUID accountId, @PathVariable UUID observationId) {
        return service.discoverFromObservation(accountId, observationId);
    }

    @PostMapping("/notifications/{notificationId}/kunye/confirm")
    public HksKunyeResponse confirmFromNotification(@PathVariable UUID notificationId) {
        return service.confirmFromNotification(notificationId);
    }

    @PostMapping("/kunyes/{id}/verify")
    public HksKunyeResponse verify(@PathVariable UUID id) { return service.verify(id); }

    @GetMapping("/accounts/{accountId}/kunyes")
    public List<HksKunyeResponse> findAll(@PathVariable UUID accountId) { return service.findAll(accountId); }

    @GetMapping("/kunyes/{id}")
    public HksKunyeResponse findOne(@PathVariable UUID id) { return service.findOne(id); }
}
