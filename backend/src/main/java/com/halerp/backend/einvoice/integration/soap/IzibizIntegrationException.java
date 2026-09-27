package com.halerp.backend.einvoice.integration.soap;

/** Carries only sanitized metadata. SOAP XML and credentials are deliberately excluded. */
public final class IzibizIntegrationException extends RuntimeException {
    private final IzibizFailureCategory category;
    private final String remoteErrorCode;

    public IzibizIntegrationException(IzibizFailureCategory category, String safeMessage) {
        this(category, safeMessage, null, null);
    }
    public IzibizIntegrationException(IzibizFailureCategory category, String safeMessage, Throwable cause) {
        this(category, safeMessage, null, cause);
    }
    public IzibizIntegrationException(IzibizFailureCategory category, String safeMessage,
                                      String remoteErrorCode, Throwable cause) {
        super(safeMessage, cause);
        this.category = category;
        this.remoteErrorCode = remoteErrorCode;
    }
    public IzibizFailureCategory category() { return category; }
    public String remoteErrorCode() { return remoteErrorCode; }
}
