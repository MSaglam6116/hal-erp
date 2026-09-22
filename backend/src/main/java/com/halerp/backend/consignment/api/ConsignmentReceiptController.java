package com.halerp.backend.consignment.api;

import com.halerp.backend.consignment.api.dto.*;
import com.halerp.backend.consignment.application.ConsignmentReceiptService;
import com.halerp.backend.consignment.domain.ConsignmentReceiptStatus;
import com.halerp.backend.shared.api.PageResponse;
import com.halerp.backend.shared.application.CreateSubmissionService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class ConsignmentReceiptController {
    private final ConsignmentReceiptService service;
    private final CreateSubmissionService submissions;
    public ConsignmentReceiptController(ConsignmentReceiptService service, CreateSubmissionService submissions) {
        this.service = service;
        this.submissions = submissions;
    }

    @PostMapping("/branches/{branchId}/consignment-receipts")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','RECEIVING') and @accessControl.branch(#branchId)")
    public ResponseEntity<ConsignmentReceiptResponse> create(@PathVariable UUID branchId,
            @Valid @RequestBody ConsignmentReceiptRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) UUID submissionKey) {
        ConsignmentReceiptResponse response = submissions.execute(submissionKey,
                "CONSIGNMENT_RECEIPT:" + branchId, request, ConsignmentReceiptResponse.class,
                () -> service.create(branchId, request));
        return ResponseEntity.created(URI.create("/api/consignment-receipts/" + response.id())).body(response);
    }

    @GetMapping("/branches/{branchId}/consignment-receipts")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','RECEIVING') and @accessControl.branch(#branchId)")
    public List<ConsignmentReceiptResponse> findByBranch(@PathVariable UUID branchId) {
        return service.findByBranch(branchId);
    }

    @GetMapping("/branches/{branchId}/consignment-receipts/search")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','RECEIVING') and @accessControl.branch(#branchId)")
    public PageResponse<ConsignmentReceiptResponse> search(@PathVariable UUID branchId,
            @RequestParam(required = false) ConsignmentReceiptStatus status,
            @RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to,
            @RequestParam(required = false) String receiptNumber, @RequestParam(required = false) UUID producerId,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "25") int size) {
        return PageResponse.from(service.search(branchId, status, from, to, receiptNumber, producerId, page, size));
    }

    @GetMapping("/consignment-receipts/{id}")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','RECEIVING')")
    public ConsignmentReceiptResponse findById(@PathVariable UUID id) { return service.findById(id); }

    @PutMapping("/consignment-receipts/{id}")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','RECEIVING')")
    public ConsignmentReceiptResponse update(@PathVariable UUID id,
                                              @Valid @RequestBody ConsignmentReceiptRequest request) {
        return service.update(id, request);
    }

    @PostMapping("/consignment-receipts/{id}/complete")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','RECEIVING')")
    public ConsignmentReceiptResponse complete(@PathVariable UUID id) { return service.complete(id); }

    @PostMapping("/consignment-receipts/{id}/reverse")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','RECEIVING')")
    public ConsignmentReceiptResponse reverse(@PathVariable UUID id,
            @Valid @RequestBody ReverseConsignmentReceiptRequest request) {
        return service.reverse(id, request);
    }
}
