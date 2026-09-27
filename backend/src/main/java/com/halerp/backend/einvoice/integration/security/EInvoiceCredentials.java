package com.halerp.backend.einvoice.integration.security;

public record EInvoiceCredentials(String username, String password) {
    public EInvoiceCredentials {
        if (blank(username) || blank(password)) {
            throw new IllegalArgumentException("Both e-Invoice credentials are required");
        }
    }
    private static boolean blank(String value) { return value == null || value.isBlank(); }
    @Override public String toString() { return "EInvoiceCredentials[REDACTED]"; }
}
