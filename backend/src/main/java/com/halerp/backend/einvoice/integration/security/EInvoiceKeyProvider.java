package com.halerp.backend.einvoice.integration.security;

public interface EInvoiceKeyProvider {
    EInvoiceKeyMaterial activeKey();
    EInvoiceKeyMaterial keyForVersion(int version);
}
