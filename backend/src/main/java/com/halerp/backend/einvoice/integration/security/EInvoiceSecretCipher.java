package com.halerp.backend.einvoice.integration.security;

import com.halerp.backend.einvoice.domain.EncryptedEInvoiceCredentials;

public interface EInvoiceSecretCipher {
    EncryptedEInvoiceCredentials encrypt(byte[] plaintext);
    byte[] decrypt(EncryptedEInvoiceCredentials encrypted);
}
