package com.halerp.backend.hks.api;

import com.halerp.backend.hks.api.dto.*;
import com.halerp.backend.hks.application.HksNotificationService;
import com.halerp.backend.hks.application.HksReconciliationService;
import com.halerp.backend.hks.domain.HksNotificationStatus;
import com.halerp.backend.hks.integration.soap.HksWriteProperties;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import java.util.UUID;

/** Durable-command administration only. There is intentionally no direct-send endpoint. */
@RestController
@RequestMapping("/api/hks/notifications")
@PreAuthorize("hasRole('ORG_ADMIN')")
public class HksNotificationController {
    private final HksNotificationService notifications;
    private final HksReconciliationService reconciliation;
    private final HksWriteProperties writes;

    public HksNotificationController(HksNotificationService notifications,
            HksReconciliationService reconciliation, HksWriteProperties writes) {
        this.notifications = notifications; this.reconciliation = reconciliation; this.writes = writes;
    }

    @PostMapping
    public ResponseEntity<HksNotificationResponse> create(@Valid @RequestBody CreateHksNotificationRequest request) {
        HksNotificationResponse value = notifications.create(request);
        return ResponseEntity.created(URI.create("/api/hks/notifications/" + value.id())).body(value);
    }
    @GetMapping public List<HksNotificationResponse> list(@RequestParam(required = false) HksNotificationStatus status) {
        return notifications.list(status);
    }
    @GetMapping("/{id}") public HksNotificationResponse get(@PathVariable UUID id) { return notifications.get(id); }
    @GetMapping("/{id}/attempts") public List<HksSubmissionAttemptResponse> attempts(@PathVariable UUID id) {
        return notifications.attempts(id);
    }
    @GetMapping("/{id}/history") public List<HksNotificationHistoryResponse> history(@PathVariable UUID id) {
        return notifications.history(id);
    }
    @GetMapping("/{id}/reconciliation-history")
    public List<HksReconciliationAttemptResponse> reconciliations(@PathVariable UUID id) {
        return notifications.reconciliations(id);
    }
    @PostMapping("/{id}/approve") public HksNotificationResponse approve(@PathVariable UUID id) {
        return notifications.approve(id);
    }
    @PostMapping("/{id}/cancel") public HksNotificationResponse cancel(@PathVariable UUID id,
            @Valid @RequestBody HksNotificationActionRequest request) {
        return notifications.cancel(id, request);
    }
    @PostMapping("/{id}/reconcile") public HksNotificationResponse reconcile(@PathVariable UUID id) {
        return reconciliation.reconcile(id);
    }
    @PostMapping("/{id}/safe-retry-approval") public HksNotificationResponse safeRetry(@PathVariable UUID id,
            @Valid @RequestBody HksNotificationActionRequest request) {
        return notifications.approveSafeRetry(id, request);
    }
    @GetMapping("/runtime-write-status") public HksWriteRuntimeStatusResponse runtimeStatus() {
        return new HksWriteRuntimeStatusResponse(writes.isDispatchEnabled(), writes.isSchedulingEnabled());
    }
}
