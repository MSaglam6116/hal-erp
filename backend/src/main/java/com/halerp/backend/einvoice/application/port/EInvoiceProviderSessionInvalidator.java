package com.halerp.backend.einvoice.application.port;

import java.util.UUID;

/** Clears all cached provider sessions belonging to one HAL e-document account. */
public interface EInvoiceProviderSessionInvalidator {
    void invalidateAccount(UUID accountId);
}
