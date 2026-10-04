package com.halerp.backend.einvoice.integration.mock;

import com.halerp.backend.einvoice.application.port.EInvoiceProviderPort;
import com.halerp.backend.einvoice.integration.security.EInvoiceCredentials;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Stand-in e-document provider used while HAL ERP has not committed to a real integrator yet.
 * Returns successful responses without touching the network - no SOAP, no GIB submission, no
 * signing. It exists only so Sale -> e-document flows can be demoed end-to-end on real customer
 * data: the Sale sees the same success response it would get from Izibiz / QNB / NES, and the
 * invoice is rendered from HAL ERP data (see {@code SaleInvoicePreviewService}). Enabled by
 * default; switch to {@code halerp.einvoice.provider=izibiz} to go live.
 */
@Component
@ConditionalOnProperty(name = "halerp.einvoice.provider", havingValue = "mock", matchIfMissing = true)
public class MockEInvoiceAdapter implements EInvoiceProviderPort {

    @Override public void login(EInvoiceCredentials credentials) {
        // Any non-empty credential set passes the mock login - account creation already enforces
        // non-blank username/password via EInvoiceCredentials's own validation.
    }

    @Override public void sendInvoice(EInvoiceCredentials credentials, SendInvoiceCommand command) {
        // No-op. The invoice content is never signed or transmitted in mock mode.
    }

    @Override public InvoiceStatus getInvoiceStatus(EInvoiceCredentials credentials, String invoiceId, String invoiceUuid) {
        return new InvoiceStatus(invoiceId, invoiceUuid, "BASARILI", "Mock sağlayıcı tarafından kabul edildi",
                "1300", "BASARIYLA TAMAMLANDI (MOCK)", "OUT");
    }

    @Override public List<InvoiceRecord> getInvoice(EInvoiceCredentials credentials, String invoiceId, String invoiceUuid) {
        return List.of(new InvoiceRecord(invoiceId, invoiceUuid, "BASARILI", "Mock sağlayıcı",
                "1300", "BASARIYLA TAMAMLANDI (MOCK)", null));
    }

    /**
     * Mock routing policy: a customer with a 10-digit VKN is treated as e-Fatura registered,
     * one with an 11-digit TCKN is treated as e-Arşiv. This matches the real GIB rule closely
     * enough for the demo without a live mükellef lookup.
     */
    @Override public TaxpayerLookup checkUser(EInvoiceCredentials credentials, String vkn) {
        if (vkn != null && vkn.length() == 10) {
            return new TaxpayerLookup(true, "urn:mail:mock-" + vkn + "@halerp.local",
                    "MOCK e-Fatura Mükellefi " + vkn);
        }
        return new TaxpayerLookup(false, null, null);
    }

    @Override public ArchiveSendResult sendArchiveInvoice(EInvoiceCredentials credentials, byte[] content) {
        return new ArchiveSendResult(null, "MOCK-" + java.util.UUID.randomUUID());
    }

    @Override public ArchiveStatus getArchiveInvoiceStatus(EInvoiceCredentials credentials, String invoiceUuid) {
        return new ArchiveStatus(null, invoiceUuid, "BASARILI", "Mock sağlayıcı tarafından kabul edildi",
                null, null, "MOCK-" + invoiceUuid);
    }

    @Override public void cancelArchiveInvoice(EInvoiceCredentials credentials, String invoiceUuid, String invoiceId, String reason) {
        // No-op. CANCELLED state is recorded locally by EInvoiceSubmissionWriter.
    }
}
