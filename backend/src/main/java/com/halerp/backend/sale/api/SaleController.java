package com.halerp.backend.sale.api;

import com.halerp.backend.sale.api.dto.*;
import com.halerp.backend.sale.application.SaleService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.*;

@RestController
@RequestMapping("/api")
public class SaleController {
    private final SaleService saleService;
    public SaleController(SaleService saleService) { this.saleService = saleService; }
    @PostMapping("/branches/{branchId}/sales")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','SALES') and @accessControl.branch(#branchId)")
    public ResponseEntity<SaleResponse> create(@PathVariable UUID branchId,
                                               @Valid @RequestBody CreateSaleRequest request) {
        SaleResponse response = saleService.create(branchId, request);
        return ResponseEntity.created(URI.create("/api/sales/" + response.id())).body(response);
    }
    @GetMapping("/branches/{branchId}/sales")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','SALES') and @accessControl.branch(#branchId)")
    public List<SaleResponse> findByBranch(@PathVariable UUID branchId) {
        return saleService.findByBranch(branchId);
    }
    @GetMapping("/sales/{id}")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','SALES') and @accessControl.sale(#id)")
    public SaleResponse findById(@PathVariable UUID id) { return saleService.findById(id); }
    @PutMapping("/sales/{id}")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','SALES')")
    public SaleResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateSaleRequest request) {
        return saleService.update(id, request);
    }
    @PostMapping("/sales/{id}/complete")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','SALES') and @accessControl.sale(#id)")
    public SaleResponse complete(@PathVariable UUID id) { return saleService.complete(id); }
    @PostMapping("/sales/{id}/cancel")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','SALES') and @accessControl.sale(#id)")
    public SaleResponse cancel(@PathVariable UUID id) { return saleService.cancel(id); }
}
