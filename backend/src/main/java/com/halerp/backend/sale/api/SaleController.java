package com.halerp.backend.sale.api;

import com.halerp.backend.shared.application.CreateSubmissionService;
import com.halerp.backend.sale.api.dto.*;
import com.halerp.backend.sale.application.SaleLastPriceService;
import com.halerp.backend.sale.application.SaleService;
import com.halerp.backend.shared.api.PageResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;

import java.net.URI;
import java.util.*;

@RestController
@RequestMapping("/api")
public class SaleController {
    private final CreateSubmissionService submissions;
    private final SaleService saleService;
    private final SaleLastPriceService lastPriceService;
    public SaleController(SaleService saleService, CreateSubmissionService submissions) { this(saleService, submissions, null); }
    @org.springframework.beans.factory.annotation.Autowired
    public SaleController(SaleService saleService, CreateSubmissionService submissions, SaleLastPriceService lastPriceService) {
        this.submissions = submissions; this.saleService = saleService; this.lastPriceService = lastPriceService; }
    @PostMapping("/branches/{branchId}/sales")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','SALES') and @accessControl.branch(#branchId)")
    public ResponseEntity<SaleResponse> create(@PathVariable UUID branchId,
                                               @Valid @RequestBody CreateSaleRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) UUID submissionKey) {
        SaleResponse response = submissions.execute(submissionKey, "SALE:" + branchId, request, SaleResponse.class,
                () -> saleService.create(branchId, request));
        return ResponseEntity.created(URI.create("/api/sales/" + response.id())).body(response);
    }
    @GetMapping("/branches/{branchId}/sales/last-prices")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','SALES') and @accessControl.branch(#branchId) and @accessControl.customer(#customerId)")
    public List<LastPriceResponse> lastPrices(@PathVariable UUID branchId, @RequestParam UUID customerId,
                                              @RequestParam List<UUID> productIds) {
        return lastPriceService.lastPrices(branchId, customerId, productIds);
    }
    @GetMapping("/branches/{branchId}/sales")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','SALES') and @accessControl.branch(#branchId)")
    public List<SaleResponse> findByBranch(@PathVariable UUID branchId) {
        return saleService.findByBranch(branchId);
    }
    @GetMapping("/branches/{branchId}/sales/search")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','SALES') and @accessControl.branch(#branchId)")
    public PageResponse<SaleResponse> search(@PathVariable UUID branchId,
            @RequestParam(required = false) com.halerp.backend.sale.domain.SaleStatus status,
            @RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to,
            @RequestParam(required = false) String saleNumber, @RequestParam(required = false) UUID customerId,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "25") int size) {
        return PageResponse.from(saleService.search(branchId, status, from, to, saleNumber, customerId, page, size));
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
