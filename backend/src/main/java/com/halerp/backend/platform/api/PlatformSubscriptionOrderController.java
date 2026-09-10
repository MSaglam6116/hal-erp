package com.halerp.backend.platform.api;

import com.halerp.backend.shared.api.PageResponse;
import com.halerp.backend.subscription.api.dto.*;
import com.halerp.backend.subscription.application.SubscriptionOrderService;
import com.halerp.backend.subscription.domain.SubscriptionOrderStatus;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

@RestController
@RequestMapping("/api/platform/subscription-orders")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class PlatformSubscriptionOrderController {
    private final SubscriptionOrderService service;

    public PlatformSubscriptionOrderController(SubscriptionOrderService service) { this.service = service; }

    @GetMapping
    public PageResponse<SubscriptionOrderResponse> list(@RequestParam(required = false) SubscriptionOrderStatus status,
                                                        @RequestParam(defaultValue = "0") int page,
                                                        @RequestParam(defaultValue = "25") int size) {
        return service.platformList(status, page, size);
    }

    @GetMapping("/{id}")
    public SubscriptionOrderResponse get(@PathVariable UUID id) { return service.platformGet(id); }

    @PostMapping("/{id}/approve")
    public SubscriptionOrderResponse approve(@PathVariable UUID id) { return service.approve(id); }

    @PostMapping("/{id}/reject")
    public SubscriptionOrderResponse reject(@PathVariable UUID id,
                                            @Valid @RequestBody RejectSubscriptionOrderRequest request) {
        return service.reject(id, request);
    }

    @GetMapping("/{id}/receipt")
    public ResponseEntity<Resource> receipt(@PathVariable UUID id) {
        var receipt = service.platformReceipt(id);
        String name = service.platformGet(id).receiptOriginalName();
        return ResponseEntity.ok().contentType(receipt.contentType()).contentLength(receipt.size())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(name, StandardCharsets.UTF_8).build().toString()).body(receipt.resource());
    }
}
