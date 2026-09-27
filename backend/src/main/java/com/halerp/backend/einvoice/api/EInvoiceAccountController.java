package com.halerp.backend.einvoice.api;

import com.halerp.backend.einvoice.api.dto.*;
import com.halerp.backend.einvoice.application.EInvoiceAccountService;
import com.halerp.backend.einvoice.application.EInvoiceConnectionTestService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/einvoice/accounts")
@PreAuthorize("hasRole('ORG_ADMIN')")
public class EInvoiceAccountController {
    private final EInvoiceAccountService service;
    private final EInvoiceConnectionTestService connectionTestService;
    public EInvoiceAccountController(EInvoiceAccountService service, EInvoiceConnectionTestService connectionTestService) {
        this.service = service; this.connectionTestService = connectionTestService;
    }

    @PostMapping
    public ResponseEntity<EInvoiceAccountResponse> create(@Valid @RequestBody CreateEInvoiceAccountRequest request) {
        EInvoiceAccountResponse response = service.create(request);
        return ResponseEntity.created(URI.create("/api/einvoice/accounts/" + response.id())).body(response);
    }
    @GetMapping public List<EInvoiceAccountResponse> findAll() { return service.findAll(); }
    @GetMapping("/{id}") public EInvoiceAccountResponse findById(@PathVariable UUID id) { return service.findById(id); }
    @PutMapping("/{id}") public EInvoiceAccountResponse update(@PathVariable UUID id,
            @Valid @RequestBody UpdateEInvoiceAccountRequest request) { return service.update(id, request); }
    @PostMapping("/{id}/credentials") public EInvoiceAccountResponse rotateCredentials(@PathVariable UUID id,
            @Valid @RequestBody EInvoiceCredentialsRequest request) { return service.rotateCredentials(id, request); }
    @PatchMapping("/{id}/enabled") public EInvoiceAccountResponse changeEnabled(@PathVariable UUID id,
            @Valid @RequestBody UpdateEInvoiceAccountEnabledRequest request) { return service.changeEnabled(id, request); }
    @PostMapping("/{id}/connection-check")
    public EInvoiceConnectionTestResponse checkConnection(@PathVariable UUID id) { return connectionTestService.check(id); }
}
