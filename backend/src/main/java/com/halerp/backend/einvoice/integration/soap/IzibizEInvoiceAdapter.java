package com.halerp.backend.einvoice.integration.soap;

import com.halerp.backend.einvoice.application.port.EInvoiceProviderPort;
import com.halerp.backend.einvoice.application.port.EInvoiceProviderAuthentication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.function.Function;

/**
 * Izibiz is wired up but turned off by default while HAL ERP is still finalising the integrator
 * selection. Explicit mock mode supports demos without touching GIB. Selecting this adapter
 * does not enable transport: the existing transport gate and configuration validation still apply.
 */
@Component
@ConditionalOnProperty(name = "halerp.einvoice.provider", havingValue = "izibiz", matchIfMissing = true)
public class IzibizEInvoiceAdapter implements EInvoiceProviderPort {
    private final IzibizSoapClient client;
    private final IzibizSessionCache sessionCache;
    public IzibizEInvoiceAdapter(IzibizSoapClient client, IzibizSessionCache sessionCache) {
        this.client = client;
        this.sessionCache = sessionCache;
    }

    @Override public void login(EInvoiceProviderAuthentication authentication) {
        String sessionId = freshLogin(authentication);
        sessionCache.put(authentication, sessionId);
    }

    @Override public void sendInvoice(EInvoiceProviderAuthentication authentication, SendInvoiceCommand command) {
        withSession(authentication, sessionId -> {
            IzibizSendInvoiceResult result = client.sendInvoice(sessionId, command.senderVkn(), command.senderAlias(),
                    command.receiverVkn(), command.receiverAlias(), command.invoiceId(), command.invoiceUuid(),
                    command.content());
            if (result == null || !command.invoiceId().equals(result.invoiceId())) {
                throw new IzibizIntegrationException(IzibizFailureCategory.MALFORMED_RESPONSE,
                        "Izibiz e-Invoice response did not match the submitted invoice identity");
            }
            return null;
        });
    }

    @Override public InvoiceStatus getInvoiceStatus(EInvoiceProviderAuthentication authentication, String invoiceId,
                                                   String invoiceUuid) {
        return withSession(authentication, sessionId -> {
            IzibizInvoiceStatusResult result = client.getInvoiceStatus(sessionId, invoiceId, invoiceUuid);
            if (result == null || !invoiceId.equals(result.id()) || !sameUuid(invoiceUuid, result.uuid())) {
                throw malformed("Izibiz e-Invoice status response did not match the requested document");
            }
            return new InvoiceStatus(result.id(), result.uuid(), result.status(), result.statusDescription(),
                    result.gibStatusCode(), result.gibStatusDescription(), result.direction());
        });
    }

    @Override public List<InvoiceRecord> getInvoice(EInvoiceProviderAuthentication authentication, String invoiceId,
                                                    String invoiceUuid) {
        return withSession(authentication, sessionId -> {
            IzibizInvoiceResult result = client.getInvoice(sessionId, invoiceId, invoiceUuid);
            if (result == null || result.invoices() == null || result.invoices().isEmpty()) {
                throw malformed("Izibiz GetInvoice response did not contain the requested document");
            }
            for (IzibizInvoiceResult.Entry entry : result.invoices()) {
                if (entry == null || !invoiceId.equals(entry.id()) || !sameUuid(invoiceUuid, entry.uuid())) {
                    throw malformed("Izibiz GetInvoice response did not match the requested document");
                }
            }
            return result.invoices().stream()
                    .map(entry -> new InvoiceRecord(entry.id(), entry.uuid(), entry.status(), entry.statusDescription(),
                            entry.gibStatusCode(), entry.gibStatusDescription(), entry.contentBase64()))
                    .toList();
        });
    }

    @Override public TaxpayerLookup checkUser(EInvoiceProviderAuthentication authentication, String vkn) {
        return withSession(authentication, sessionId -> {
            IzibizCheckUserResult result = client.checkUser(sessionId, vkn);
            if (result == null || (result.registered()
                    ? !vkn.equals(result.identifier()) || result.alias() == null || result.alias().isBlank()
                    : result.identifier() != null || result.alias() != null || result.title() != null)) {
                throw malformed("Izibiz taxpayer response did not contain correlated registration evidence");
            }
            return new TaxpayerLookup(result.registered(), result.alias(), result.title());
        });
    }

    @Override public ArchiveSendResult sendArchiveInvoice(EInvoiceProviderAuthentication authentication,
                                                          byte[] content) {
        return withSession(authentication, sessionId -> {
            IzibizArchiveSendResult result = client.sendArchiveInvoice(sessionId, content);
            if (result == null || result.invoiceId() == null || result.invoiceId().isBlank()
                    || result.webKey() == null || result.webKey().isBlank()) {
                throw malformed("Izibiz archive response did not contain acceptance evidence");
            }
            return new ArchiveSendResult(result.invoiceId(), result.webKey());
        });
    }

    @Override public ArchiveStatus getArchiveInvoiceStatus(EInvoiceProviderAuthentication authentication,
                                                           String invoiceId, String invoiceUuid) {
        return withSession(authentication, sessionId -> {
            IzibizArchiveStatusResult result = client.getEArchiveInvoiceStatus(sessionId, invoiceUuid);
            if (result == null || !invoiceId.equals(result.invoiceId()) || !sameUuid(invoiceUuid, result.uuid())) {
                throw malformed("Izibiz archive status response did not match the requested document");
            }
            return new ArchiveStatus(result.invoiceId(), result.uuid(), result.status(), result.statusDescription(),
                    result.emailStatus(), result.emailStatusDescription(), result.webKey());
        });
    }

    @Override public void cancelArchiveInvoice(EInvoiceProviderAuthentication authentication, String invoiceUuid,
                                               String invoiceId, String reason) {
        withSession(authentication, sessionId -> {
            client.cancelEArchiveInvoice(sessionId, invoiceUuid, invoiceId, reason);
            return null;
        });
    }

    /**
     * Runs {@code operation} against a cached (or freshly acquired) session. A session that the
     * server actually rejects surfaces as AUTHENTICATION_FAILURE (HTTP 401/403, see
     * IzibizSoapClient) - that failure mode means the request was rejected before any business
     * processing happened, so retrying once with a fresh login is safe and never risks a duplicate
     * SendInvoice. Any other failure category (business error, timeout, malformed response, ...) is
     * not retried here.
     */
    private <T> T withSession(EInvoiceProviderAuthentication authentication, Function<String, T> operation) {
        String sessionId = sessionCache.getOrLogin(authentication, () -> freshLogin(authentication));
        try {
            return operation.apply(sessionId);
        } catch (IzibizIntegrationException exception) {
            if (exception.category() != IzibizFailureCategory.AUTHENTICATION_FAILURE) throw exception;
            sessionCache.invalidate(authentication, sessionId);
            return operation.apply(sessionCache.getOrLogin(authentication, () -> freshLogin(authentication)));
        }
    }
    private String freshLogin(EInvoiceProviderAuthentication authentication) {
        IzibizLoginResult result = client.login(authentication.credentials().username(),
                authentication.credentials().password());
        if (result == null || result.sessionId() == null || result.sessionId().isBlank()) {
            throw malformed("Izibiz login response did not contain a session");
        }
        return result.sessionId();
    }

    private static boolean sameUuid(String expected, String actual) {
        return expected != null && actual != null && expected.equalsIgnoreCase(actual);
    }

    private static IzibizIntegrationException malformed(String safeMessage) {
        return new IzibizIntegrationException(IzibizFailureCategory.MALFORMED_RESPONSE, safeMessage);
    }
}
