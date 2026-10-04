package com.halerp.backend.einvoice.api;

import com.halerp.backend.einvoice.api.dto.EInvoiceRoutingDecisionResponse;
import com.halerp.backend.einvoice.api.dto.EInvoiceSubmissionResponse;
import com.halerp.backend.einvoice.api.dto.IssueSaleEInvoiceRequest;
import com.halerp.backend.einvoice.api.dto.SaleInvoicePreviewResponse;
import com.halerp.backend.einvoice.application.SaleEInvoiceIssuanceService;
import com.halerp.backend.einvoice.application.SaleInvoicePreviewService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/einvoice/sales")
@PreAuthorize("hasRole('ORG_ADMIN')")
public class EInvoiceSaleController {
    private final SaleEInvoiceIssuanceService service;
    private final SaleInvoicePreviewService previewService;
    public EInvoiceSaleController(SaleEInvoiceIssuanceService service, SaleInvoicePreviewService previewService) {
        this.service = service;
        this.previewService = previewService;
    }

    @GetMapping("/{saleId}/routing-decision")
    public EInvoiceRoutingDecisionResponse decide(@PathVariable UUID saleId) { return service.decide(saleId); }

    @PostMapping("/{saleId}/issue")
    public EInvoiceSubmissionResponse issue(@PathVariable UUID saleId,
            @Valid @RequestBody IssueSaleEInvoiceRequest request) {
        return service.issue(saleId, request.contentBase64());
    }

    /** Renders the printable invoice preview without sending anything to a provider. */
    @GetMapping("/{saleId}/invoice-preview")
    public SaleInvoicePreviewResponse preview(@PathVariable UUID saleId) {
        return previewService.preview(saleId);
    }
}
