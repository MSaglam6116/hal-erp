package com.halerp.backend.einvoice.api;

import com.halerp.backend.einvoice.api.dto.EInvoiceRoutingDecisionResponse;
import com.halerp.backend.einvoice.api.dto.EInvoiceSubmissionResponse;
import com.halerp.backend.einvoice.api.dto.IssueSaleEInvoiceRequest;
import com.halerp.backend.einvoice.application.SaleEInvoiceIssuanceService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/einvoice/sales")
@PreAuthorize("hasRole('ORG_ADMIN')")
public class EInvoiceSaleController {
    private final SaleEInvoiceIssuanceService service;
    public EInvoiceSaleController(SaleEInvoiceIssuanceService service) { this.service = service; }

    @GetMapping("/{saleId}/routing-decision")
    public EInvoiceRoutingDecisionResponse decide(@PathVariable UUID saleId) { return service.decide(saleId); }

    @PostMapping("/{saleId}/issue")
    public EInvoiceSubmissionResponse issue(@PathVariable UUID saleId,
            @Valid @RequestBody IssueSaleEInvoiceRequest request) {
        return service.issue(saleId, request.contentBase64());
    }
}
