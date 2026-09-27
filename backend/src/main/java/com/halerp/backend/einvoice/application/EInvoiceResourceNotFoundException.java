package com.halerp.backend.einvoice.application;

/** Deliberately generic so cross-tenant identifiers cannot be enumerated through response differences. */
public class EInvoiceResourceNotFoundException extends RuntimeException {
    public EInvoiceResourceNotFoundException() { super("E-Invoice resource not found"); }
}
