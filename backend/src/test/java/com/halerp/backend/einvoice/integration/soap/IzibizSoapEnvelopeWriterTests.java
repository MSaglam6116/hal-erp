package com.halerp.backend.einvoice.integration.soap;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

class IzibizSoapEnvelopeWriterTests {
    private final IzibizSoapEnvelopeWriter writer = new IzibizSoapEnvelopeWriter();

    @Test void loginWrapperIsQualifiedButFieldsAreNot() throws Exception {
        Element wrapper = parseWrapper(writer.writeLogin("HAL_ERP", "user", "secret"));
        assertThat(wrapper.getLocalName()).isEqualTo("LoginRequest");
        assertThat(wrapper.getNamespaceURI()).isEqualTo("http://schemas.i2i.com/ei/wsdl");
        Element header = child(wrapper, "REQUEST_HEADER");
        assertThat(header.getNamespaceURI()).isNull();
        assertThat(text(child(header, "SESSION_ID"))).isEqualTo("-1");
        assertThat(text(child(header, "APPLICATION_NAME"))).isEqualTo("HAL_ERP");
        assertThat(text(child(wrapper, "USER_NAME"))).isEqualTo("user");
        assertThat(text(child(wrapper, "PASSWORD"))).isEqualTo("secret");
    }

    @Test void sendInvoiceCarriesSenderReceiverAttributesAndBase64Content() throws Exception {
        byte[] content = "<Invoice/>".getBytes(StandardCharsets.UTF_8);
        Element wrapper = parseWrapper(writer.writeSendInvoice("session-1", "HAL_ERP",
                "1111111111", "urn:mail:sender@izibiz.com.tr",
                "2222222222", "urn:mail:receiver@izibiz.com.tr",
                "IZI2026000000001", "b3f1c2f0-1111-2222-3333-444455556666", content));
        assertThat(text(child(child(wrapper, "REQUEST_HEADER"), "SESSION_ID"))).isEqualTo("session-1");
        Element sender = child(wrapper, "SENDER");
        assertThat(sender.getAttribute("vkn")).isEqualTo("1111111111");
        assertThat(sender.getAttribute("alias")).isEqualTo("urn:mail:sender@izibiz.com.tr");
        Element invoice = child(wrapper, "INVOICE");
        assertThat(invoice.getAttribute("ID")).isEqualTo("IZI2026000000001");
        assertThat(invoice.getAttribute("UUID")).isEqualTo("b3f1c2f0-1111-2222-3333-444455556666");
        assertThat(Base64.getDecoder().decode(text(child(invoice, "CONTENT")))).isEqualTo(content);
    }

    @Test void getInvoiceStatusOmitsUuidWhenOnlyIdIsSupplied() throws Exception {
        Element wrapper = parseWrapper(writer.writeGetInvoiceStatus("session-1", "HAL_ERP", "IZI2026000000001", null));
        Element invoice = child(wrapper, "INVOICE");
        assertThat(invoice.getAttribute("ID")).isEqualTo("IZI2026000000001");
        assertThat(invoice.hasAttribute("UUID")).isFalse();
    }

    @Test void getInvoiceUsesSearchKeyWrapper() throws Exception {
        Element wrapper = parseWrapper(writer.writeGetInvoice("session-1", "HAL_ERP", null, "uuid-1"));
        Element searchKey = child(wrapper, "INVOICE_SEARCH_KEY");
        assertThat(text(child(searchKey, "UUID"))).isEqualTo("uuid-1");
    }

    @Test void checkUserQueriesByVknIdentifierOnly() throws Exception {
        Element wrapper = parseWrapper(writer.writeCheckUser("session-1", "HAL_ERP", "1234567890"));
        assertThat(wrapper.getLocalName()).isEqualTo("CheckUserRequest");
        Element user = child(wrapper, "USER");
        assertThat(text(child(user, "IDENTIFIER"))).isEqualTo("1234567890");
    }

    @Test void archiveInvoiceExtendedUsesTheArchiveNamespaceAndMarksItAsANormalEarsivInvoice() throws Exception {
        byte[] content = "<Invoice/>".getBytes(StandardCharsets.UTF_8);
        Element wrapper = parseWrapper(writer.writeArchiveInvoiceExtended("session-1", "HAL_ERP", content));
        assertThat(wrapper.getLocalName()).isEqualTo("ArchiveInvoiceExtendedRequest");
        assertThat(wrapper.getNamespaceURI()).isEqualTo("http://schemas.i2i.com/ei/wsdl/archive");
        Element properties = child(child(wrapper, "ArchiveInvoiceExtendedContent"), "INVOICE_PROPERTIES");
        assertThat(text(child(properties, "EARSIV_FLAG"))).isEqualTo("Y");
        assertThat(text(child(child(properties, "EARSIV_PROPERTIES"), "EARSIV_TYPE"))).isEqualTo("NORMAL");
        assertThat(Base64.getDecoder().decode(text(child(properties, "INVOICE_CONTENT")))).isEqualTo(content);
    }

    @Test void getEArchiveInvoiceStatusSendsTheUuidDirectlyUnderTheWrapper() throws Exception {
        Element wrapper = parseWrapper(writer.writeGetEArchiveInvoiceStatus("session-1", "HAL_ERP", "uuid-1"));
        assertThat(text(child(wrapper, "UUID"))).isEqualTo("uuid-1");
    }

    @Test void cancelEArchiveInvoiceCarriesUuidIdAndReason() throws Exception {
        Element wrapper = parseWrapper(writer.writeCancelEArchiveInvoice("session-1", "HAL_ERP", "uuid-1", "EAR1", "iade"));
        Element cancelContent = child(wrapper, "CancelEArsivInvoiceContent");
        assertThat(text(child(cancelContent, "FATURA_UUID"))).isEqualTo("uuid-1");
        assertThat(text(child(cancelContent, "FATURA_ID"))).isEqualTo("EAR1");
        assertThat(text(child(cancelContent, "IPTAL_NOTU"))).isEqualTo("iade");
    }

    private static Element parseWrapper(byte[] envelope) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        Document document = factory.newDocumentBuilder().parse(new ByteArrayInputStream(envelope));
        Element body = child(document.getDocumentElement(), "Body");
        return child(body, null);
    }
    private static Element child(Element parent, String localName) {
        NodeList children = parent.getChildNodes();
        for (int index = 0; index < children.getLength(); index++) {
            Node node = children.item(index);
            if (node instanceof Element element
                    && (localName == null || localName.equals(element.getLocalName()))) return element;
        }
        throw new AssertionError("Missing child " + localName + " under " + parent.getNodeName());
    }
    private static String text(Element element) { return element.getTextContent(); }
}
