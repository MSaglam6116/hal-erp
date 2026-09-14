package com.halerp.backend.receiving.api;

import com.halerp.backend.shared.application.CreateSubmissionService;
import com.halerp.backend.receiving.api.dto.CreateGoodsReceiptRequest;
import com.halerp.backend.receiving.api.dto.GoodsReceiptResponse;
import com.halerp.backend.receiving.api.dto.UpdateGoodsReceiptRequest;
import com.halerp.backend.receiving.application.GoodsReceiptService;
import com.halerp.backend.shared.api.PageResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class GoodsReceiptController {
    private final CreateSubmissionService submissions;
    private final GoodsReceiptService goodsReceiptService;
    public GoodsReceiptController(GoodsReceiptService goodsReceiptService, CreateSubmissionService submissions) {
        this.submissions = submissions;
        this.goodsReceiptService = goodsReceiptService;
    }
    @PostMapping("/branches/{branchId}/goods-receipts")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','RECEIVING') and @accessControl.branch(#branchId)")
    public ResponseEntity<GoodsReceiptResponse> create(@PathVariable UUID branchId,
                                                       @Valid @RequestBody CreateGoodsReceiptRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) UUID submissionKey) {
        GoodsReceiptResponse response = submissions.execute(submissionKey, "GOODS_RECEIPT:" + branchId, request, GoodsReceiptResponse.class,
                () -> goodsReceiptService.create(branchId, request));
        return ResponseEntity.created(URI.create("/api/goods-receipts/" + response.id())).body(response);
    }
    @GetMapping("/branches/{branchId}/goods-receipts")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','RECEIVING') and @accessControl.branch(#branchId)")
    public List<GoodsReceiptResponse> findByBranch(@PathVariable UUID branchId) {
        return goodsReceiptService.findByBranch(branchId);
    }
    @GetMapping("/branches/{branchId}/goods-receipts/search")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','RECEIVING') and @accessControl.branch(#branchId)")
    public PageResponse<GoodsReceiptResponse> search(@PathVariable UUID branchId,
            @RequestParam(required = false) com.halerp.backend.receiving.domain.GoodsReceiptStatus status,
            @RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to,
            @RequestParam(required = false) String receiptNumber, @RequestParam(required = false) UUID producerId,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "25") int size) {
        return PageResponse.from(goodsReceiptService.search(branchId, status, from, to, receiptNumber, producerId, page, size));
    }
    @GetMapping("/goods-receipts/{id}")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','RECEIVING') and @accessControl.receipt(#id)")
    public GoodsReceiptResponse findById(@PathVariable UUID id) { return goodsReceiptService.findById(id); }
    @PutMapping("/goods-receipts/{id}")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','RECEIVING')")
    public GoodsReceiptResponse update(@PathVariable UUID id,
                                       @Valid @RequestBody UpdateGoodsReceiptRequest request) {
        return goodsReceiptService.update(id, request);
    }
    @PostMapping("/goods-receipts/{id}/complete")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','RECEIVING') and @accessControl.receipt(#id)")
    public GoodsReceiptResponse complete(@PathVariable UUID id) { return goodsReceiptService.complete(id); }
    @PostMapping("/goods-receipts/{id}/reverse")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','RECEIVING')")
    public GoodsReceiptResponse reverse(@PathVariable UUID id) { return goodsReceiptService.reverse(id); }
    @PostMapping("/goods-receipts/{id}/cancel")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','RECEIVING') and @accessControl.receipt(#id)")
    public GoodsReceiptResponse cancel(@PathVariable UUID id) { return goodsReceiptService.cancel(id); }
}
