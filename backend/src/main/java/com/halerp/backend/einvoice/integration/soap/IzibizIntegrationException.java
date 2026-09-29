package com.halerp.backend.einvoice.integration.soap;

import com.halerp.backend.einvoice.application.port.EInvoiceProviderException;

/** Carries only sanitized metadata. SOAP XML and credentials are deliberately excluded. */
public final class IzibizIntegrationException extends EInvoiceProviderException {
    private final IzibizFailureCategory category;

    public IzibizIntegrationException(IzibizFailureCategory category, String safeMessage) {
        this(category, safeMessage, null, null);
    }
    public IzibizIntegrationException(IzibizFailureCategory category, String safeMessage, Throwable cause) {
        this(category, safeMessage, null, cause);
    }
    public IzibizIntegrationException(IzibizFailureCategory category, String safeMessage,
                                      String remoteErrorCode, Throwable cause) {
        super(FailureCategory.valueOf(category.name()), safeMessage, remoteErrorCode, cause);
        this.category = category;
    }
    public IzibizFailureCategory category() { return category; }
}
