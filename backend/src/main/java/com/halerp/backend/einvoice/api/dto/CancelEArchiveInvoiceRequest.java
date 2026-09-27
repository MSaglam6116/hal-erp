package com.halerp.backend.einvoice.api.dto;

import com.halerp.backend.shared.validation.SafeText;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CancelEArchiveInvoiceRequest(@NotBlank @Size(max = 500) @SafeText String reason) {}
