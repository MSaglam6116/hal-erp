package com.halerp.backend.einvoice.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * {@code contentBase64} is the caller-supplied UBL-TR invoice XML/zip; HAL ERP does not generate
 * UBL-TR content from Sale data yet, so a document must be produced and pasted in for now.
 */
public record IssueSaleEInvoiceRequest(@NotBlank @Size(max = 6_000_000) String contentBase64) {
    @Override public String toString() { return "IssueSaleEInvoiceRequest[content=OMITTED]"; }
}
