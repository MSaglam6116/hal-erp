package com.halerp.backend.einvoice.application.port;

import com.halerp.backend.einvoice.integration.security.EInvoiceCredentials;

import java.util.List;

/**
 * Boundary between core e-Invoice application logic and a specific e-document provider (Izibiz
 * today). Core logic must never reference the provider's SOAP client, XML schema or endpoints
 * directly - and, deliberately, never sees a session token either: session acquisition and caching
 * (Izibiz sessions last 8 hours) is entirely the adapter's concern.
 */
public interface EInvoiceProviderPort {
    /** Verifies the credentials work. Used for the account "connection check" action; throws on failure. */
    void login(EInvoiceCredentials credentials);
    void sendInvoice(EInvoiceCredentials credentials, SendInvoiceCommand command);
    InvoiceStatus getInvoiceStatus(EInvoiceCredentials credentials, String invoiceId, String invoiceUuid);
    List<InvoiceRecord> getInvoice(EInvoiceCredentials credentials, String invoiceId, String invoiceUuid);

    /** VKN lookup against GİB's e-Fatura mükellef registry - the routing decision for Sales invoicing. */
    TaxpayerLookup checkUser(EInvoiceCredentials credentials, String vkn);

    ArchiveSendResult sendArchiveInvoice(EInvoiceCredentials credentials, byte[] content);
    ArchiveStatus getArchiveInvoiceStatus(EInvoiceCredentials credentials, String invoiceUuid);
    void cancelArchiveInvoice(EInvoiceCredentials credentials, String invoiceUuid, String invoiceId, String reason);

    record SendInvoiceCommand(String senderVkn, String senderAlias, String receiverVkn, String receiverAlias,
                              String invoiceId, String invoiceUuid, byte[] content) {}

    record InvoiceStatus(String id, String uuid, String status, String statusDescription,
                         String gibStatusCode, String gibStatusDescription, String direction) {}

    record InvoiceRecord(String id, String uuid, String status, String statusDescription,
                         String gibStatusCode, String gibStatusDescription, String contentBase64) {}

    record TaxpayerLookup(boolean registered, String alias, String title) {}

    record ArchiveSendResult(String invoiceId, String webKey) {}

    record ArchiveStatus(String invoiceId, String uuid, String status, String statusDescription,
                         String emailStatus, String emailStatusDescription, String webKey) {}
}
