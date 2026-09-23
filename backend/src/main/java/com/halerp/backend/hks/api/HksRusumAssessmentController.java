package com.halerp.backend.hks.api;

import com.halerp.backend.hks.api.dto.*;
import com.halerp.backend.hks.application.HksRusumAssessmentService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Read-only inspection of local hal rüsumu assessments, plus operator management of the
 * bildirim-type classification mapping they depend on. Calculation itself is entirely
 * system-triggered off Phase 5D notification/allocation lifecycle events (see
 * {@code HksRusumCalculationService}), never user-initiated, so a user can never assign an
 * unsupported official verification/payment status. The sole exception is {@link #recompute}, which
 * only ever re-derives an existing NEEDS_REVIEW assessment from already-verified inputs - it cannot
 * create a new assessment, change an already-settled one, or set any official/payment field.
 */
@RestController
@RequestMapping("/api/hks")
@PreAuthorize("hasRole('ORG_ADMIN')")
public class HksRusumAssessmentController {
    private final HksRusumAssessmentService service;
    public HksRusumAssessmentController(HksRusumAssessmentService service) { this.service = service; }

    @GetMapping("/rusum-assessments/{id}")
    public HksRusumAssessmentResponse get(@PathVariable UUID id) { return service.get(id); }

    @GetMapping("/rusum-assessments")
    public List<HksRusumAssessmentResponse> list() { return service.list(); }

    @GetMapping("/sale-items/{saleItemId}/rusum-assessments")
    public List<HksRusumAssessmentResponse> findAllBySaleItem(@PathVariable UUID saleItemId) {
        return service.findAllBySaleItem(saleItemId);
    }

    @GetMapping("/kunye-allocations/{kunyeAllocationId}/rusum-assessment")
    public HksRusumAssessmentResponse findByAllocation(@PathVariable UUID kunyeAllocationId) {
        return service.findByAllocation(kunyeAllocationId);
    }

    /**
     * Re-derives the local assessment once missing evidence (almost always a bildirim-type
     * classification) is believed to be available. Only ever changes a NEEDS_REVIEW assessment;
     * never exposes the underlying bildirim's decrypted payload.
     */
    @PostMapping("/kunye-allocations/{kunyeAllocationId}/rusum-assessment/recompute")
    public HksRusumAssessmentResponse recompute(@PathVariable UUID kunyeAllocationId) {
        return service.recompute(kunyeAllocationId);
    }

    @PostMapping("/accounts/{accountId}/rusum-notification-type-classifications")
    public HksRusumNotificationTypeClassificationResponse classify(@PathVariable UUID accountId,
            @Valid @RequestBody CreateHksRusumNotificationTypeClassificationRequest request) {
        return service.classify(accountId, request);
    }

    @GetMapping("/accounts/{accountId}/rusum-notification-type-classifications")
    public List<HksRusumNotificationTypeClassificationResponse> listClassifications(@PathVariable UUID accountId) {
        return service.listClassifications(accountId);
    }
}
