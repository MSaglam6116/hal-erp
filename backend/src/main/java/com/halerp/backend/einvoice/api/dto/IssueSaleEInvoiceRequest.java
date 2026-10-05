package com.halerp.backend.einvoice.api.dto;

import jakarta.validation.constraints.Size;

/**
 * {@code contentBase64} is the caller-supplied UBL-TR invoice XML/zip. In mock-provider mode the
 * content is unused (the mock never signs or transmits anything) and may be omitted; a real
 * integrator adapter requires it.
 */
public record IssueSaleEInvoiceRequest(@Size(max = 6_000_000) String contentBase64) {
    @Override public String toString() { return "IssueSaleEInvoiceRequest[content=OMITTED]"; }
}
