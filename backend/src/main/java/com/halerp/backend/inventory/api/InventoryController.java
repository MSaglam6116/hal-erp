package com.halerp.backend.inventory.api;

import com.halerp.backend.inventory.api.dto.BranchInventoryResponse;
import com.halerp.backend.inventory.api.dto.LotInventoryResponse;
import com.halerp.backend.inventory.api.dto.ProductLotInventoryResponse;
import com.halerp.backend.inventory.api.dto.InventoryMovementResponse;
import com.halerp.backend.inventory.application.InventoryMovementQueryService;
import com.halerp.backend.inventory.application.InventoryQueryService;
import com.halerp.backend.inventory.application.InventoryOperationSummaryService;
import com.halerp.backend.inventory.api.dto.InventoryOperationSummaryResponse;
import com.halerp.backend.inventory.domain.InventoryMovementType;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.shared.api.PageResponse;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.List;
import java.util.UUID;
import java.time.Instant;
import java.time.LocalDate;

@RestController
@RequestMapping("/api")
public class InventoryController {
    private final InventoryQueryService inventoryQueryService;
    private final InventoryMovementQueryService movementQueryService;
    private final InventoryOperationSummaryService operationSummaryService;
    public InventoryController(InventoryQueryService inventoryQueryService,
                               InventoryMovementQueryService movementQueryService,
                               InventoryOperationSummaryService operationSummaryService) {
        this.inventoryQueryService = inventoryQueryService;
        this.movementQueryService = movementQueryService;
        this.operationSummaryService = operationSummaryService;
    }

    @GetMapping("/inventory/operation-summary")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','SALES','RECEIVING') and @accessControl.branch(#branchId)")
    public PageResponse<InventoryOperationSummaryResponse> getOperationSummary(
            @RequestParam UUID branchId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) UUID productId,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return PageResponse.from(operationSummaryService.summarize(branchId, from, to, productId, search, page, size));
    }
    @GetMapping("/branches/{branchId}/inventory")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','SALES','RECEIVING') and @accessControl.branch(#branchId)")
    public List<BranchInventoryResponse> getBranchInventory(@PathVariable UUID branchId) {
        return inventoryQueryService.getBranchInventory(branchId);
    }
    @GetMapping("/lots/{lotId}/inventory")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','SALES','RECEIVING') and @accessControl.lot(#lotId)")
    public LotInventoryResponse getLotInventory(@PathVariable UUID lotId) {
        return inventoryQueryService.getLotInventory(lotId);
    }
    @GetMapping("/branches/{branchId}/products/{productId}/lots")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','SALES','RECEIVING') and @accessControl.branch(#branchId)")
    public List<ProductLotInventoryResponse> getProductLots(
            @PathVariable UUID branchId, @PathVariable UUID productId,
            @RequestParam(required = false) UnitOfMeasure unit) {
        return inventoryQueryService.getProductLots(branchId, productId, unit);
    }

    @GetMapping("/branches/{branchId}/inventory-movements")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','SALES','RECEIVING') and @accessControl.branch(#branchId)")
    public PageResponse<InventoryMovementResponse> getBranchMovements(
            @PathVariable UUID branchId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) UUID productId,
            @RequestParam(required = false) UUID lotId,
            @RequestParam(required = false) InventoryMovementType movementType,
            @RequestParam(required = false) String referenceType,
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return PageResponse.from(movementQueryService.branchHistory(branchId, from, to, productId, lotId,
                movementType, referenceType, search, page, size));
    }

    @GetMapping("/products/{productId}/inventory-movements")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','SALES','RECEIVING') and @accessControl.branch(#branchId)")
    public PageResponse<InventoryMovementResponse> getProductMovements(
            @PathVariable UUID productId, @RequestParam UUID branchId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) UUID lotId,
            @RequestParam(required = false) InventoryMovementType movementType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return PageResponse.from(movementQueryService.productHistory(productId, branchId, from, to, lotId, movementType, page, size));
    }

    @GetMapping("/lots/{lotId}/inventory-movements")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','SALES','RECEIVING') and @accessControl.lot(#lotId)")
    public PageResponse<InventoryMovementResponse> getLotMovements(
            @PathVariable UUID lotId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) InventoryMovementType movementType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return PageResponse.from(movementQueryService.lotHistory(lotId, from, to, movementType, page, size));
    }
}
