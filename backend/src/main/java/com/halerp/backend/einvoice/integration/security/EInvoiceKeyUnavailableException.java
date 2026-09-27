package com.halerp.backend.einvoice.integration.security;

public class EInvoiceKeyUnavailableException extends RuntimeException {
    public EInvoiceKeyUnavailableException() { super("E-Invoice credential encryption key is unavailable or invalid"); }
}
