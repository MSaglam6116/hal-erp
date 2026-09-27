package com.halerp.backend.einvoice.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreateEInvoiceSubmissionRequest(
        @NotNull UUID accountId,
        @NotBlank @Pattern(regexp = "[A-Z0-9]{16}") String invoiceNumber,
        @NotBlank @Pattern(regexp = "[0-9a-fA-F-]{36}") String invoiceUuid,
        @NotBlank @Pattern(regexp = "\\d{10,11}") String receiverVkn,
        @NotBlank @Size(max = 200) String receiverAlias,
        @NotBlank @Size(max = 6_000_000) String contentBase64
) {
    @Override public String toString() {
        return "CreateEInvoiceSubmissionRequest[invoiceNumber=" + invoiceNumber + ", content=OMITTED]";
    }
}
