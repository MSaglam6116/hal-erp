package com.halerp.backend.einvoice.application.port;

import java.util.List;

/**
 * Boundary between core e-Invoice application logic and a specific e-document provider (Izibiz
 * today). Core logic must never reference the provider's SOAP client, XML schema or endpoints
 * directly - and, deliberately, never sees a session token either: session acquisition and caching
 * (Izibiz sessions last 8 hours) is entirely the adapter's concern.
 * A normal return means the adapter validated the operation's required response evidence. Provider
 * rejection, transport failure and malformed/ambiguous evidence surface as {@link EInvoiceProviderException}.
 */
public interface EInvoiceProviderPort {
    /** Verifies the credentials work. Used for the account "connection check" action; throws on failure. */
    void login(EInvoiceProviderAuthentication authentication);
    void sendInvoice(EInvoiceProviderAuthentication authentication, SendInvoiceCommand command);
    InvoiceStatus getInvoiceStatus(EInvoiceProviderAuthentication authentication, String invoiceId, String invoiceUuid);
    List<InvoiceRecord> getInvoice(EInvoiceProviderAuthentication authentication, String invoiceId, String invoiceUuid);

    /** VKN lookup against GİB's e-Fatura mükellef registry - the routing decision for Sales invoicing. */
    TaxpayerLookup checkUser(EInvoiceProviderAuthentication authentication, String vkn);

    ArchiveSendResult sendArchiveInvoice(EInvoiceProviderAuthentication authentication, byte[] content);
    ArchiveStatus getArchiveInvoiceStatus(EInvoiceProviderAuthentication authentication, String invoiceId,
                                          String invoiceUuid);
    void cancelArchiveInvoice(EInvoiceProviderAuthentication authentication, String invoiceUuid, String invoiceId,
                              String reason);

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
