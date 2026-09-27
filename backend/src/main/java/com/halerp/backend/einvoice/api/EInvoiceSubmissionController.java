package com.halerp.backend.einvoice.api;

import com.halerp.backend.einvoice.api.dto.CancelEArchiveInvoiceRequest;
import com.halerp.backend.einvoice.api.dto.CreateEInvoiceSubmissionRequest;
import com.halerp.backend.einvoice.api.dto.EInvoiceInvoiceRecordResponse;
import com.halerp.backend.einvoice.api.dto.EInvoiceSubmissionResponse;
import com.halerp.backend.einvoice.application.EInvoiceSubmissionService;
import com.halerp.backend.einvoice.application.port.EInvoiceProviderPort;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/einvoice/submissions")
@PreAuthorize("hasRole('ORG_ADMIN')")
public class EInvoiceSubmissionController {
    private final EInvoiceSubmissionService service;
    public EInvoiceSubmissionController(EInvoiceSubmissionService service) { this.service = service; }

    @PostMapping
    public ResponseEntity<EInvoiceSubmissionResponse> create(@Valid @RequestBody CreateEInvoiceSubmissionRequest request) {
        EInvoiceSubmissionResponse response = service.create(request);
        return ResponseEntity.created(URI.create("/api/einvoice/submissions/" + response.id())).body(response);
    }
    @GetMapping public List<EInvoiceSubmissionResponse> findAll() { return service.findAll(); }
    @GetMapping("/{id}") public EInvoiceSubmissionResponse findById(@PathVariable UUID id) { return service.findById(id); }
    @PostMapping("/{id}/refresh-status")
    public EInvoiceSubmissionResponse refreshStatus(@PathVariable UUID id) { return service.refreshStatus(id); }
    @PostMapping("/{id}/cancel-archive")
    public EInvoiceSubmissionResponse cancelArchive(@PathVariable UUID id,
            @Valid @RequestBody CancelEArchiveInvoiceRequest request) {
        return service.cancelArchiveInvoice(id, request.reason());
    }
    @GetMapping("/{id}/invoice")
    public List<EInvoiceInvoiceRecordResponse> fetchInvoice(@PathVariable UUID id) {
        return service.fetchInvoice(id).stream()
                .map(record -> new EInvoiceInvoiceRecordResponse(record.id(), record.uuid(), record.status(),
                        record.statusDescription(), record.gibStatusCode(), record.gibStatusDescription(),
                        record.contentBase64()))
                .toList();
    }
}
