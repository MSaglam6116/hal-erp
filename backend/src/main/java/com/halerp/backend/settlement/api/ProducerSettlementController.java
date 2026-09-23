package com.halerp.backend.settlement.api;

import com.halerp.backend.settlement.api.dto.*;
import com.halerp.backend.settlement.application.ProducerSettlementService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Minimum useful API for Phase 5F producer consignment settlement (icmal). Financial confirmation
 * and reversal require ORG_ADMIN, matching every other financially-confirming HAL ERP endpoint.
 */
@RestController
@RequestMapping("/api/settlement")
@PreAuthorize("hasRole('ORG_ADMIN')")
public class ProducerSettlementController {
    private final ProducerSettlementService service;
    public ProducerSettlementController(ProducerSettlementService service) { this.service = service; }

    @GetMapping("/branches/{branchId}/eligible-consignment-sales")
    public List<EligibleConsignmentSalePortionResponse> findEligible(@PathVariable UUID branchId,
            @RequestParam UUID producerId, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate cutoffDate) {
        return service.findEligible(branchId, producerId, cutoffDate);
    }

    @PostMapping("/branches/{branchId}/producer-settlements")
    public ResponseEntity<ProducerSettlementResponse> createDraft(@PathVariable UUID branchId,
            @Valid @RequestBody CreateProducerSettlementRequest request) {
        ProducerSettlementResponse response = service.createDraft(branchId, request);
        return ResponseEntity.created(URI.create("/api/settlement/producer-settlements/" + response.id())).body(response);
    }

    @GetMapping("/producer-settlements/{id}")
    public ProducerSettlementResponse get(@PathVariable UUID id) { return service.get(id); }

    @GetMapping("/branches/{branchId}/producer-settlements")
    public List<ProducerSettlementResponse> findByBranch(@PathVariable UUID branchId) { return service.findByBranch(branchId); }

    @GetMapping("/producers/{producerId}/producer-settlements")
    public List<ProducerSettlementResponse> findByProducer(@PathVariable UUID producerId) {
        return service.findByProducer(producerId);
    }

    @PutMapping("/producer-settlements/{id}")
    public ProducerSettlementResponse updateDraft(@PathVariable UUID id,
            @Valid @RequestBody UpdateProducerSettlementDraftRequest request) {
        return service.updateDraftAndRecalculate(id, request);
    }

    @PostMapping("/producer-settlements/{id}/recalculate")
    public ProducerSettlementResponse recalculate(@PathVariable UUID id) { return service.recalculate(id); }

    @PostMapping("/producer-settlements/{id}/deductions")
    public ProducerSettlementResponse addDeduction(@PathVariable UUID id,
            @Valid @RequestBody AddSettlementDeductionRequest request) {
        return service.addDeduction(id, request);
    }

    @DeleteMapping("/producer-settlements/{id}/deductions/{deductionId}")
    public ProducerSettlementResponse removeDeduction(@PathVariable UUID id, @PathVariable UUID deductionId) {
        return service.removeDeduction(id, deductionId);
    }

    @PostMapping("/producer-settlements/{id}/confirm")
    public ProducerSettlementResponse confirm(@PathVariable UUID id) { return service.confirm(id); }

    @PostMapping("/producer-settlements/{id}/reverse")
    public ProducerSettlementResponse reverse(@PathVariable UUID id, @Valid @RequestBody ReverseProducerSettlementRequest request) {
        return service.reverse(id, request);
    }
}
