package com.halerp.backend.einvoice.integration.soap;

import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Builds SOAP 1.1 document/literal-wrapped requests against Izibiz's i2i-schema WSDLs
 * (AuthenticationWS, EInvoiceWS, EIArchiveWS). The wrapper element (e.g. LoginRequest) is qualified
 * with its service's WSDL target namespace; every descendant is unqualified, matching
 * elementFormDefault="unqualified" (the default, left unset) on all of the vendor's imported XSDs.
 */
final class IzibizSoapEnvelopeWriter {
    private static final String SOAP_NS = "http://schemas.xmlsoap.org/soap/envelope/";
    private static final String WSDL_NS = "http://schemas.i2i.com/ei/wsdl";
    private static final String ARCHIVE_WSDL_NS = "http://schemas.i2i.com/ei/wsdl/archive";

    byte[] writeLogin(String applicationName, String username, String password) {
        return build(WSDL_NS, "LoginRequest", xml -> {
            writeRequestHeader(xml, "-1", applicationName);
            writeText(xml, "USER_NAME", username);
            writeText(xml, "PASSWORD", password);
        });
    }

    byte[] writeSendInvoice(String sessionId, String applicationName, String senderVkn, String senderAlias,
                            String receiverVkn, String receiverAlias, String invoiceId, String invoiceUuid,
                            byte[] content) {
        return build(WSDL_NS, "SendInvoiceRequest", xml -> {
            writeRequestHeader(xml, sessionId, applicationName);
            writePartyElement(xml, "SENDER", senderVkn, senderAlias);
            writePartyElement(xml, "RECEIVER", receiverVkn, receiverAlias);
            xml.writeStartElement("INVOICE");
            xml.writeAttribute("ID", invoiceId);
            xml.writeAttribute("UUID", invoiceUuid);
            writeText(xml, "CONTENT", Base64.getEncoder().encodeToString(content));
            xml.writeEndElement();
        });
    }

    byte[] writeGetInvoiceStatus(String sessionId, String applicationName, String invoiceId, String invoiceUuid) {
        return build(WSDL_NS, "GetInvoiceStatusRequest", xml -> {
            writeRequestHeader(xml, sessionId, applicationName);
            xml.writeStartElement("INVOICE");
            if (invoiceId != null) xml.writeAttribute("ID", invoiceId);
            if (invoiceUuid != null) xml.writeAttribute("UUID", invoiceUuid);
            xml.writeEndElement();
        });
    }

    byte[] writeGetInvoice(String sessionId, String applicationName, String invoiceId, String invoiceUuid) {
        return build(WSDL_NS, "GetInvoiceRequest", xml -> {
            writeRequestHeader(xml, sessionId, applicationName);
            xml.writeStartElement("INVOICE_SEARCH_KEY");
            if (invoiceId != null) writeText(xml, "ID", invoiceId);
            if (invoiceUuid != null) writeText(xml, "UUID", invoiceUuid);
            xml.writeEndElement();
        });
    }

    /** VKN-only lookup against GİB's e-Fatura mükellef registry. */
    byte[] writeCheckUser(String sessionId, String applicationName, String vkn) {
        return build(WSDL_NS, "CheckUserRequest", xml -> {
            writeRequestHeader(xml, sessionId, applicationName);
            xml.writeStartElement("USER");
            writeText(xml, "IDENTIFIER", vkn);
            xml.writeEndElement();
        });
    }

    byte[] writeArchiveInvoiceExtended(String sessionId, String applicationName, byte[] content) {
        return build(ARCHIVE_WSDL_NS, "ArchiveInvoiceExtendedRequest", xml -> {
            writeRequestHeader(xml, sessionId, applicationName);
            xml.writeStartElement("ArchiveInvoiceExtendedContent");
            xml.writeStartElement("INVOICE_PROPERTIES");
            writeText(xml, "EARSIV_FLAG", "Y");
            xml.writeStartElement("EARSIV_PROPERTIES");
            writeText(xml, "EARSIV_TYPE", "NORMAL");
            xml.writeEndElement();
            writeText(xml, "INVOICE_CONTENT", Base64.getEncoder().encodeToString(content));
            xml.writeEndElement();
            xml.writeEndElement();
        });
    }

    byte[] writeGetEArchiveInvoiceStatus(String sessionId, String applicationName, String invoiceUuid) {
        return build(ARCHIVE_WSDL_NS, "GetEArchiveInvoiceStatusRequest", xml -> {
            writeRequestHeader(xml, sessionId, applicationName);
            writeText(xml, "UUID", invoiceUuid);
        });
    }

    byte[] writeCancelEArchiveInvoice(String sessionId, String applicationName, String invoiceUuid,
                                      String invoiceId, String reason) {
        return build(ARCHIVE_WSDL_NS, "CancelEArchiveInvoiceRequest", xml -> {
            writeRequestHeader(xml, sessionId, applicationName);
            xml.writeStartElement("CancelEArsivInvoiceContent");
            writeText(xml, "FATURA_UUID", invoiceUuid);
            if (invoiceId != null) writeText(xml, "FATURA_ID", invoiceId);
            if (reason != null) writeText(xml, "IPTAL_NOTU", reason);
            xml.writeEndElement();
        });
    }

    private static void writeRequestHeader(XMLStreamWriter xml, String sessionId, String applicationName)
            throws XMLStreamException {
        xml.writeStartElement("REQUEST_HEADER");
        writeText(xml, "SESSION_ID", sessionId);
        writeText(xml, "APPLICATION_NAME", applicationName);
        xml.writeEndElement();
    }

    private static void writePartyElement(XMLStreamWriter xml, String name, String vkn, String alias)
            throws XMLStreamException {
        if (vkn == null && alias == null) return;
        xml.writeStartElement(name);
        if (vkn != null) xml.writeAttribute("vkn", vkn);
        if (alias != null) xml.writeAttribute("alias", alias);
        xml.writeEndElement();
    }

    private static void writeText(XMLStreamWriter xml, String name, String value) throws XMLStreamException {
        xml.writeStartElement(name);
        xml.writeCharacters(value);
        xml.writeEndElement();
    }

    @FunctionalInterface
    private interface BodyWriter {
        void write(XMLStreamWriter xml) throws XMLStreamException;
    }

    private static byte[] build(String wsdlNamespace, String wrapperElementName, BodyWriter body) {
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream(1024);
            XMLStreamWriter xml = XMLOutputFactory.newFactory()
                    .createXMLStreamWriter(output, StandardCharsets.UTF_8.name());
            xml.writeStartDocument(StandardCharsets.UTF_8.name(), "1.0");
            xml.setPrefix("soapenv", SOAP_NS);
            xml.writeStartElement("soapenv", "Envelope", SOAP_NS);
            xml.writeNamespace("soapenv", SOAP_NS);
            xml.writeStartElement("soapenv", "Body", SOAP_NS);

            xml.setPrefix("i", wsdlNamespace);
            xml.writeStartElement("i", wrapperElementName, wsdlNamespace);
            xml.writeNamespace("i", wsdlNamespace);
            body.write(xml);
            xml.writeEndElement();

            xml.writeEndElement();
            xml.writeEndElement();
            xml.writeEndDocument();
            xml.close();
            return output.toByteArray();
        } catch (XMLStreamException exception) {
            throw new IllegalStateException("Izibiz request construction failed", exception);
        }
    }
}
