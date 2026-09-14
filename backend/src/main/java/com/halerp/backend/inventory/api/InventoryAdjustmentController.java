package com.halerp.backend.inventory.api;

import com.halerp.backend.shared.application.CreateSubmissionService;
import com.halerp.backend.inventory.api.dto.CreateStockAdjustmentRequest;
import com.halerp.backend.inventory.api.dto.StockAdjustmentResponse;
import com.halerp.backend.inventory.application.StockAdjustmentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api")
public class InventoryAdjustmentController {
    private final CreateSubmissionService submissions;
    private final StockAdjustmentService service;

    public InventoryAdjustmentController(StockAdjustmentService service, CreateSubmissionService submissions) {
        this.submissions = submissions;
        this.service = service;
    }

    @PostMapping("/branches/{branchId}/inventory-adjustments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER') and @accessControl.branch(#branchId)")
    public StockAdjustmentResponse create(@PathVariable UUID branchId,
                                          @Valid @RequestBody CreateStockAdjustmentRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) UUID submissionKey) {
        return submissions.execute(submissionKey, "STOCK_ADJUSTMENT:" + branchId, request, StockAdjustmentResponse.class,
                () -> service.create(branchId, request));
    }

    @GetMapping("/inventory-adjustments/{adjustmentId}")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','SALES','RECEIVING')")
    public StockAdjustmentResponse detail(@PathVariable UUID adjustmentId) {
        return service.findById(adjustmentId);
    }

    @PostMapping("/inventory-adjustments/{adjustmentId}/reverse")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER')")
    public StockAdjustmentResponse reverse(@PathVariable UUID adjustmentId) {
        return service.reverse(adjustmentId);
    }
}
