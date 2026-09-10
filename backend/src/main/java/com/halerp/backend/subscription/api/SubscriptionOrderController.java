package com.halerp.backend.subscription.api;

import com.halerp.backend.subscription.api.dto.*;
import com.halerp.backend.subscription.application.SubscriptionOrderService;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/api/subscription/orders")
@PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER')")
public class SubscriptionOrderController {
    private final SubscriptionOrderService service;

    public SubscriptionOrderController(SubscriptionOrderService service) { this.service = service; }

    @PostMapping
    public ResponseEntity<SubscriptionOrderResponse> create(@Valid @RequestBody CreateSubscriptionOrderRequest request) {
        var result = service.create(request);
        return ResponseEntity.created(URI.create("/api/subscription/orders/" + result.id())).body(result);
    }

    @GetMapping
    public List<SubscriptionOrderResponse> history() { return service.tenantHistory(); }

    @GetMapping("/{id}")
    public SubscriptionOrderResponse get(@PathVariable UUID id) { return service.tenantGet(id); }

    @PostMapping(value = "/{id}/payment-report", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public SubscriptionOrderResponse reportPayment(@PathVariable UUID id,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate transferDate,
            @RequestParam(required = false) String senderAccountName,
            @RequestParam(required = false) String paymentNote,
            @RequestParam boolean acknowledged,
            @RequestPart(required = false) MultipartFile receipt) {
        if (!acknowledged) throw new com.halerp.backend.subscription.application.SubscriptionOrderException(
                HttpStatus.BAD_REQUEST, "Ödemenin gönderildiği onaylanmalıdır.");
        return service.reportPayment(id, transferDate, senderAccountName, paymentNote, receipt);
    }

    @PostMapping("/{id}/cancel")
    public SubscriptionOrderResponse cancel(@PathVariable UUID id) { return service.cancelTenant(id); }

    @GetMapping("/{id}/receipt")
    public ResponseEntity<Resource> receipt(@PathVariable UUID id) {
        var receipt = service.tenantReceipt(id);
        String name = service.tenantGet(id).receiptOriginalName();
        return ResponseEntity.ok().contentType(receipt.contentType()).contentLength(receipt.size())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(name, StandardCharsets.UTF_8).build().toString()).body(receipt.resource());
    }
}
