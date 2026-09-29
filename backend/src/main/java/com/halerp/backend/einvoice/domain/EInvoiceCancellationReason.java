package com.halerp.backend.einvoice.domain;

import com.halerp.backend.shared.validation.InputRules;

/** One validation/storage/audit contract for an e-Archive cancellation reason. */
public final class EInvoiceCancellationReason {
    public static final int MAX_LENGTH = 300;

    private EInvoiceCancellationReason() {}

    public static String normalize(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Cancellation reason is required");
        }
        if (value.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("Cancellation reason must not exceed 300 characters");
        }
        if (!InputRules.isSafeText(value)) {
            throw new IllegalArgumentException("Cancellation reason contains invalid characters");
        }
        String normalized = value.trim();
        return normalized;
    }
}
