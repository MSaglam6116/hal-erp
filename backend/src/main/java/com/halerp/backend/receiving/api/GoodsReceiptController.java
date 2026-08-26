package com.halerp.backend.receiving.api;

import com.halerp.backend.receiving.api.dto.CreateGoodsReceiptRequest;
import com.halerp.backend.receiving.api.dto.GoodsReceiptResponse;
import com.halerp.backend.receiving.application.GoodsReceiptService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class GoodsReceiptController {
    private final GoodsReceiptService goodsReceiptService;
    public GoodsReceiptController(GoodsReceiptService goodsReceiptService) {
        this.goodsReceiptService = goodsReceiptService;
    }
    @PostMapping("/branches/{branchId}/goods-receipts")
    public ResponseEntity<GoodsReceiptResponse> create(@PathVariable UUID branchId,
                                                       @Valid @RequestBody CreateGoodsReceiptRequest request) {
        GoodsReceiptResponse response = goodsReceiptService.create(branchId, request);
        return ResponseEntity.created(URI.create("/api/goods-receipts/" + response.id())).body(response);
    }
    @GetMapping("/branches/{branchId}/goods-receipts")
    public List<GoodsReceiptResponse> findByBranch(@PathVariable UUID branchId) {
        return goodsReceiptService.findByBranch(branchId);
    }
    @GetMapping("/goods-receipts/{id}")
    public GoodsReceiptResponse findById(@PathVariable UUID id) { return goodsReceiptService.findById(id); }
    @PostMapping("/goods-receipts/{id}/complete")
    public GoodsReceiptResponse complete(@PathVariable UUID id) { return goodsReceiptService.complete(id); }
    @PostMapping("/goods-receipts/{id}/cancel")
    public GoodsReceiptResponse cancel(@PathVariable UUID id) { return goodsReceiptService.cancel(id); }
}
