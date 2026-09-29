package com.halerp.backend.einvoice.application.port;

/**
 * Provider-independent failure contract. A normal provider-port return means the adapter validated
 * operation-specific acceptance evidence; rejection and ambiguous/malformed outcomes are explicit.
 */
public class EInvoiceProviderException extends RuntimeException {
    public enum FailureCategory {
        SOAP_FAULT,
        HTTP_ERROR,
        TLS_ERROR,
        TIMEOUT,
        MALFORMED_RESPONSE,
        AUTHENTICATION_FAILURE,
        BUSINESS_ERROR,
        TRANSPORT_DISABLED
    }

    private final FailureCategory failureCategory;
    private final String remoteErrorCode;

    public EInvoiceProviderException(FailureCategory failureCategory, String safeMessage) {
        this(failureCategory, safeMessage, null, null);
    }

    public EInvoiceProviderException(FailureCategory failureCategory, String safeMessage,
                                     String remoteErrorCode, Throwable cause) {
        super(safeMessage, cause);
        if (failureCategory == null) throw new IllegalArgumentException("Failure category is required");
        this.failureCategory = failureCategory;
        this.remoteErrorCode = remoteErrorCode;
    }

    public FailureCategory failureCategory() { return failureCategory; }
    public String remoteErrorCode() { return remoteErrorCode; }
}
