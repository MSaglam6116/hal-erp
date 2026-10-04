package com.halerp.backend.einvoice.integration.soap;

import com.halerp.backend.einvoice.application.port.EInvoiceProviderPort;
import com.halerp.backend.einvoice.integration.security.EInvoiceCredentials;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.function.Function;

/**
 * Izibiz is wired up but turned off by default while HAL ERP is still finalising the integrator
 * selection. Activate with {@code halerp.einvoice.provider=izibiz}; the default {@code mock}
 * adapter stays active otherwise so Sale -> e-document flows keep working end-to-end for the
 * customer demo without touching GIB.
 */
@Component
@ConditionalOnProperty(name = "halerp.einvoice.provider", havingValue = "izibiz")
public class IzibizEInvoiceAdapter implements EInvoiceProviderPort {
    private final IzibizSoapClient client;
    private final IzibizSessionCache sessionCache;
    public IzibizEInvoiceAdapter(IzibizSoapClient client, IzibizSessionCache sessionCache) {
        this.client = client;
        this.sessionCache = sessionCache;
    }

    @Override public void login(EInvoiceCredentials credentials) {
        String sessionId = client.login(credentials.username(), credentials.password()).sessionId();
        sessionCache.put(credentials.username(), sessionId);
    }

    @Override public void sendInvoice(EInvoiceCredentials credentials, SendInvoiceCommand command) {
        withSession(credentials, sessionId -> {
            client.sendInvoice(sessionId, command.senderVkn(), command.senderAlias(),
                    command.receiverVkn(), command.receiverAlias(), command.invoiceId(), command.invoiceUuid(),
                    command.content());
            return null;
        });
    }

    @Override public InvoiceStatus getInvoiceStatus(EInvoiceCredentials credentials, String invoiceId, String invoiceUuid) {
        return withSession(credentials, sessionId -> {
            IzibizInvoiceStatusResult result = client.getInvoiceStatus(sessionId, invoiceId, invoiceUuid);
            return new InvoiceStatus(result.id(), result.uuid(), result.status(), result.statusDescription(),
                    result.gibStatusCode(), result.gibStatusDescription(), result.direction());
        });
    }

    @Override public List<InvoiceRecord> getInvoice(EInvoiceCredentials credentials, String invoiceId, String invoiceUuid) {
        return withSession(credentials, sessionId -> client.getInvoice(sessionId, invoiceId, invoiceUuid).invoices().stream()
                .map(entry -> new InvoiceRecord(entry.id(), entry.uuid(), entry.status(), entry.statusDescription(),
                        entry.gibStatusCode(), entry.gibStatusDescription(), entry.contentBase64()))
                .toList());
    }

    @Override public TaxpayerLookup checkUser(EInvoiceCredentials credentials, String vkn) {
        return withSession(credentials, sessionId -> {
            IzibizCheckUserResult result = client.checkUser(sessionId, vkn);
            return new TaxpayerLookup(result.registered(), result.alias(), result.title());
        });
    }

    @Override public ArchiveSendResult sendArchiveInvoice(EInvoiceCredentials credentials, byte[] content) {
        return withSession(credentials, sessionId -> {
            IzibizArchiveSendResult result = client.sendArchiveInvoice(sessionId, content);
            return new ArchiveSendResult(result.invoiceId(), result.webKey());
        });
    }

    @Override public ArchiveStatus getArchiveInvoiceStatus(EInvoiceCredentials credentials, String invoiceUuid) {
        return withSession(credentials, sessionId -> {
            IzibizArchiveStatusResult result = client.getEArchiveInvoiceStatus(sessionId, invoiceUuid);
            return new ArchiveStatus(result.invoiceId(), result.uuid(), result.status(), result.statusDescription(),
                    result.emailStatus(), result.emailStatusDescription(), result.webKey());
        });
    }

    @Override public void cancelArchiveInvoice(EInvoiceCredentials credentials, String invoiceUuid, String invoiceId,
                                               String reason) {
        withSession(credentials, sessionId -> {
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
    private <T> T withSession(EInvoiceCredentials credentials, Function<String, T> operation) {
        String sessionId = sessionCache.getOrLogin(credentials.username(), () -> freshLogin(credentials));
        try {
            return operation.apply(sessionId);
        } catch (IzibizIntegrationException exception) {
            if (exception.category() != IzibizFailureCategory.AUTHENTICATION_FAILURE) throw exception;
            sessionCache.invalidate(credentials.username());
            return operation.apply(sessionCache.getOrLogin(credentials.username(), () -> freshLogin(credentials)));
        }
    }
    private String freshLogin(EInvoiceCredentials credentials) {
        return client.login(credentials.username(), credentials.password()).sessionId();
    }
}
