package com.halerp.backend.einvoice.integration.soap;

public enum IzibizFailureCategory {
    SOAP_FAULT,
    HTTP_ERROR,
    TLS_ERROR,
    TIMEOUT,
    MALFORMED_RESPONSE,
    AUTHENTICATION_FAILURE,
    BUSINESS_ERROR,
    TRANSPORT_DISABLED
}
