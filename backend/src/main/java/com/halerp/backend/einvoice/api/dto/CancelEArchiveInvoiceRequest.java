package com.halerp.backend.einvoice.api.dto;

import com.halerp.backend.shared.validation.SafeText;
import com.halerp.backend.einvoice.domain.EInvoiceCancellationReason;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CancelEArchiveInvoiceRequest(
        @NotBlank @Size(max = EInvoiceCancellationReason.MAX_LENGTH) @SafeText String reason) {}
