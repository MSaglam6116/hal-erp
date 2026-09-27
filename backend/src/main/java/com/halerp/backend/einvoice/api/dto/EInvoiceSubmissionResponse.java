package com.halerp.backend.einvoice.api.dto;

import com.halerp.backend.einvoice.domain.EInvoiceDocumentType;
import com.halerp.backend.einvoice.domain.EInvoiceSubmissionStatus;

import java.time.Instant;
import java.util.UUID;

public record EInvoiceSubmissionResponse(
        UUID id, UUID organizationId, UUID accountId, EInvoiceDocumentType documentType, UUID saleId,
        String invoiceNumber, String invoiceUuid, String receiverVkn, String receiverAlias,
        EInvoiceSubmissionStatus status, String gibStatusCode, String gibStatusDescription, String webKey,
        String lastErrorCategory, String lastErrorMessage, int attemptCount, Instant sentAt, Instant lastCheckedAt,
        Instant createdAt, Instant updatedAt
) {}
