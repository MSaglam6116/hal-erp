package com.halerp.backend.hks.integration.soap;

public enum HksFailureCategory {
    TRANSPORT_SUCCESS_BUSINESS_ERROR,
    SOAP_FAULT,
    HTTP_ERROR,
    TLS_ERROR,
    TIMEOUT,
    MALFORMED_RESPONSE,
    DATA_QUALITY_ERROR,
    AUTHENTICATION_FAILURE,
    UNKNOWN_REMOTE_ERROR,
    TRANSPORT_DISABLED
}
