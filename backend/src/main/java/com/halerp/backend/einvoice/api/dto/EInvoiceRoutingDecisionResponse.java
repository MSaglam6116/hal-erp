package com.halerp.backend.einvoice.api.dto;

import com.halerp.backend.einvoice.domain.EInvoiceDocumentType;

import java.util.UUID;

public record EInvoiceRoutingDecisionResponse(
        UUID saleId, String customerVkn, EInvoiceDocumentType documentType, boolean taxpayerRegistered,
        String gibAlias, String gibTitle
) {}
