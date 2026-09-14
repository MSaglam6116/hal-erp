package com.halerp.backend.financial.api;

import com.halerp.backend.financial.api.dto.*;
import com.halerp.backend.shared.application.CreateSubmissionService;
import com.halerp.backend.financial.application.*;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/api")
public class FinancialController {
    private final FinancialTransactionService transactionService;
    private final CreateSubmissionService submissions;
    private final FinancialQueryService queryService;
    public FinancialController(FinancialTransactionService transactionService, FinancialQueryService queryService, CreateSubmissionService submissions) {
        this.submissions = submissions;
        this.transactionService = transactionService; this.queryService = queryService;
    }

    @PostMapping("/customers/{customerId}/collections")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','CASHIER') and @accessControl.customer(#customerId) and @accessControl.branch(#request.branchId)")
    public ResponseEntity<CustomerCollectionResponse> createCollection(@PathVariable UUID customerId,
            @Valid @RequestBody CreateCustomerCollectionRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) UUID submissionKey) {
        CustomerCollectionResponse response = submissions.execute(submissionKey, "COLLECTION:" + customerId, request, CustomerCollectionResponse.class,
                () -> transactionService.createCollection(customerId, request));
        return ResponseEntity.created(URI.create("/api/collections/" + response.id())).body(response);
    }
    @PostMapping("/collections/{id}/cancel")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','CASHIER') and @accessControl.collection(#id)")
    public CustomerCollectionResponse cancelCollection(@PathVariable UUID id) {
        return transactionService.cancelCollection(id);
    }
    @PostMapping("/producers/{producerId}/payments")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','CASHIER') and @accessControl.producer(#producerId) and @accessControl.branch(#request.branchId)")
    public ResponseEntity<ProducerPaymentResponse> createPayment(@PathVariable UUID producerId,
            @Valid @RequestBody CreateProducerPaymentRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) UUID submissionKey) {
        ProducerPaymentResponse response = submissions.execute(submissionKey, "PAYMENT:" + producerId, request, ProducerPaymentResponse.class,
                () -> transactionService.createPayment(producerId, request));
        return ResponseEntity.created(URI.create("/api/producer-payments/" + response.id())).body(response);
    }
    @PostMapping("/producer-payments/{id}/cancel")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','CASHIER') and @accessControl.producerPayment(#id)")
    public ProducerPaymentResponse cancelPayment(@PathVariable UUID id) {
        return transactionService.cancelPayment(id);
    }
    @GetMapping("/customers/{customerId}/balance")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','SALES','CASHIER') and @accessControl.customer(#customerId)")
    public FinancialBalanceResponse customerBalance(@PathVariable UUID customerId) {
        return queryService.customerBalance(customerId);
    }
    @GetMapping("/customers/{customerId}/financial-movements")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','SALES','CASHIER') and @accessControl.customer(#customerId)")
    public List<FinancialMovementResponse> customerMovements(@PathVariable UUID customerId) {
        return queryService.customerMovements(customerId);
    }
    @GetMapping("/producers/{producerId}/balance")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','CASHIER') and @accessControl.producer(#producerId)")
    public FinancialBalanceResponse producerBalance(@PathVariable UUID producerId) {
        return queryService.producerBalance(producerId);
    }
    @GetMapping("/producers/{producerId}/financial-movements")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','CASHIER') and @accessControl.producer(#producerId)")
    public List<FinancialMovementResponse> producerMovements(@PathVariable UUID producerId) {
        return queryService.producerMovements(producerId);
    }
    @GetMapping("/customers/{customerId}/statement")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','SALES','CASHIER') and @accessControl.customer(#customerId)")
    public FinancialStatementResponse customerStatement(@PathVariable UUID customerId,
            @RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to,
            @RequestParam(required = false) com.halerp.backend.financial.domain.FinancialMovementType movementType,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "25") int size) {
        return queryService.customerStatement(customerId, from, to, movementType, page, size);
    }
    @GetMapping("/producers/{producerId}/statement")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','CASHIER') and @accessControl.producer(#producerId)")
    public FinancialStatementResponse producerStatement(@PathVariable UUID producerId,
            @RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to,
            @RequestParam(required = false) com.halerp.backend.financial.domain.FinancialMovementType movementType,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "25") int size) {
        return queryService.producerStatement(producerId, from, to, movementType, page, size);
    }
    @GetMapping("/organizations/{organizationId}/customers/balances")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','SALES','CASHIER') and @accessControl.organization(#organizationId)")
    public List<PartyBalanceResponse> customerBalances(@PathVariable UUID organizationId) {
        return queryService.customerBalances(organizationId);
    }
    @GetMapping("/organizations/{organizationId}/producers/balances")
    @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','CASHIER') and @accessControl.organization(#organizationId)")
    public List<PartyBalanceResponse> producerBalances(@PathVariable UUID organizationId) {
        return queryService.producerBalances(organizationId);
    }
}
