package com.halerp.backend.einvoice.integration.mock;

import com.halerp.backend.einvoice.application.port.EInvoiceProviderPort;
import com.halerp.backend.einvoice.application.port.EInvoiceProviderAuthentication;
import com.halerp.backend.einvoice.application.port.EInvoiceProviderException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;
import java.io.ByteArrayInputStream;
import java.util.UUID;
import java.util.zip.ZipInputStream;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/**
 * Stand-in e-document provider used while HAL ERP has not committed to a real integrator yet.
 * Returns successful responses without touching the network - no SOAP, no GIB submission, no
 * signing. It exists only so Sale -> e-document flows can be demoed end-to-end on synthetic
 * data: the Sale sees the same success response it would get from Izibiz / QNB / NES, and the
 * invoice is rendered from HAL ERP data (see {@code SaleInvoicePreviewService}). Enable it
 * explicitly with {@code halerp.einvoice.provider=mock}. Real-provider selection never enables transport.
 */
@Component
@ConditionalOnProperty(name = "halerp.einvoice.provider", havingValue = "mock")
public class MockEInvoiceAdapter implements EInvoiceProviderPort {

    @Override public void login(EInvoiceProviderAuthentication authentication) {
        // Any non-empty credential set passes the mock login - account creation already enforces
        // non-blank username/password via EInvoiceCredentials's own validation.
    }

    @Override public void sendInvoice(EInvoiceProviderAuthentication authentication, SendInvoiceCommand command) {
        // No-op. The invoice content is never signed or transmitted in mock mode.
    }

    @Override public InvoiceStatus getInvoiceStatus(EInvoiceProviderAuthentication authentication, String invoiceId, String invoiceUuid) {
        return new InvoiceStatus(invoiceId, invoiceUuid, "BASARILI", "Mock sağlayıcı tarafından kabul edildi",
                "1300", "BASARIYLA TAMAMLANDI (MOCK)", "OUT");
    }

    @Override public List<InvoiceRecord> getInvoice(EInvoiceProviderAuthentication authentication, String invoiceId, String invoiceUuid) {
        return List.of(new InvoiceRecord(invoiceId, invoiceUuid, "BASARILI", "Mock sağlayıcı",
                "1300", "BASARIYLA TAMAMLANDI (MOCK)", null));
    }

    /**
     * Mock routing policy: a customer with a 10-digit VKN is treated as e-Fatura registered,
     * one with an 11-digit TCKN is treated as e-Arşiv. This is a demonstration convention,
     * not evidence of actual GIB registration.
     */
    @Override public TaxpayerLookup checkUser(EInvoiceProviderAuthentication authentication, String vkn) {
        if (vkn != null && vkn.length() == 10) {
            return new TaxpayerLookup(true, "urn:mail:mock-" + vkn + "@halerp.local",
                    "MOCK e-Fatura Mükellefi " + vkn);
        }
        return new TaxpayerLookup(false, null, null);
    }

    @Override public ArchiveSendResult sendArchiveInvoice(EInvoiceProviderAuthentication authentication, byte[] content) {
        String[] identity = archiveIdentity(content);
        return new ArchiveSendResult(identity[0], "MOCK-" + identity[1]);
    }

    @Override public ArchiveStatus getArchiveInvoiceStatus(EInvoiceProviderAuthentication authentication, String invoiceId, String invoiceUuid) {
        return new ArchiveStatus(invoiceId, invoiceUuid, "BASARILI", "Mock sağlayıcı tarafından kabul edildi",
                null, null, "MOCK-" + invoiceUuid);
    }

    @Override public void cancelArchiveInvoice(EInvoiceProviderAuthentication authentication, String invoiceUuid, String invoiceId, String reason) {
        // No-op. CANCELLED state is recorded locally by EInvoiceSubmissionWriter.
    }

    private static String[] archiveIdentity(byte[] content) {
        try {
            if (content == null || content.length == 0 || content.length > 6_000_000) throw new IllegalArgumentException();
            byte[] xml = content;
            if (content.length >= 4 && content[0] == 'P' && content[1] == 'K') {
                try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(content))) {
                    byte[] selected = null;
                    for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                        if (entry.isDirectory()) continue;
                        if (selected != null) throw new IllegalArgumentException();
                        selected = zip.readNBytes(6_000_001);
                        if (selected.length == 0 || selected.length > 6_000_000) throw new IllegalArgumentException();
                    }
                    if (selected == null) throw new IllegalArgumentException();
                    xml = selected;
                }
            }
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            var builder = factory.newDocumentBuilder();
            builder.setErrorHandler(new org.xml.sax.helpers.DefaultHandler() {
                @Override public void error(org.xml.sax.SAXParseException error) throws org.xml.sax.SAXException { throw error; }
                @Override public void fatalError(org.xml.sax.SAXParseException error) throws org.xml.sax.SAXException { throw error; }
            });
            Element invoice = builder.parse(new ByteArrayInputStream(xml)).getDocumentElement();
            if (!"Invoice".equals(invoice.getLocalName()) || !"urn:oasis:names:specification:ubl:schema:xsd:Invoice-2".equals(invoice.getNamespaceURI())) {
                throw new IllegalArgumentException();
            }
            String number = directText(invoice, "ID");
            String uuid = directText(invoice, "UUID");
            if (!number.matches("[A-Z0-9]{16}")) throw new IllegalArgumentException();
            UUID.fromString(uuid);
            return new String[]{number, uuid};
        } catch (Exception exception) {
            throw new EInvoiceProviderException(EInvoiceProviderException.FailureCategory.MALFORMED_RESPONSE,
                    "Mock e-document content has no valid invoice identity");
        }
    }

    private static String directText(Element invoice, String name) {
        String result = null;
        for (Node node = invoice.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element && name.equals(element.getLocalName())
                    && "urn:oasis:names:specification:ubl:schema:xsd:CommonBasicComponents-2".equals(element.getNamespaceURI())) {
                if (result != null) throw new IllegalArgumentException();
                result = element.getTextContent().trim();
            }
        }
        if (result == null || result.isEmpty()) throw new IllegalArgumentException();
        return result;
    }
}
