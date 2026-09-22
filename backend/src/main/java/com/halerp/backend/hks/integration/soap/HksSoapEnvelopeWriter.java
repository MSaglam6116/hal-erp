package com.halerp.backend.hks.integration.soap;

import com.halerp.backend.hks.integration.contract.HksService;
import com.halerp.backend.hks.integration.security.HksCredentials;

import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

public final class HksSoapEnvelopeWriter {
    static final String SOAP_11_NAMESPACE = "http://schemas.xmlsoap.org/soap/envelope/";
    static final String XSI_NAMESPACE = "http://www.w3.org/2001/XMLSchema-instance";
    static final String ARRAYS_NAMESPACE = "http://schemas.microsoft.com/2003/10/Serialization/Arrays";
    static final String BILDIRIM_MODEL_NAMESPACE = "http://schemas.datacontract.org/2004/07/GTB.HKS.Bildirim.Model";

    public byte[] write(HksSoapRequest request, HksCredentials credentials) {
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream(1024);
            XMLStreamWriter xml = XMLOutputFactory.newFactory()
                    .createXMLStreamWriter(output, StandardCharsets.UTF_8.name());
            xml.writeStartDocument(StandardCharsets.UTF_8.name(), "1.0");
            xml.setPrefix("s", SOAP_11_NAMESPACE);
            xml.writeStartElement("s", "Envelope", SOAP_11_NAMESPACE);
            xml.writeNamespace("s", SOAP_11_NAMESPACE);
            xml.writeStartElement("s", "Body", SOAP_11_NAMESPACE);
            xml.writeStartElement("", request.operation().requestWrapper(), HksService.WEB_SERVICES_NAMESPACE);
            xml.writeDefaultNamespace(HksService.WEB_SERVICES_NAMESPACE);

            xml.writeStartElement("", "Istek", HksService.WEB_SERVICES_NAMESPACE);
            xml.writeNamespace("a", request.operation().service().contractNamespace());
            xml.writeNamespace("i", XSI_NAMESPACE);
            if (request.requestFields().stream().anyMatch(field -> usesNamespace(field, ARRAYS_NAMESPACE))) {
                xml.writeNamespace("b", ARRAYS_NAMESPACE);
            }
            if (request.requestFields().stream().anyMatch(field -> usesNamespace(field, BILDIRIM_MODEL_NAMESPACE))) {
                xml.writeNamespace("c", BILDIRIM_MODEL_NAMESPACE);
            }
            for (HksSoapElement field : request.requestFields()) writeElement(xml, field);
            xml.writeEndElement();

            writeText(xml, "Password", credentials.password());
            writeText(xml, "ServicePassword", credentials.servicePassword());
            writeText(xml, "UserName", credentials.username());
            xml.writeEndElement();
            xml.writeEndElement();
            xml.writeEndElement();
            xml.writeEndDocument();
            xml.close();
            return output.toByteArray();
        } catch (XMLStreamException exception) {
            throw new IllegalStateException("HKS request construction failed", exception);
        }
    }

    private static boolean usesNamespace(HksSoapElement element, String namespace) {
        return namespace.equals(element.namespace())
                || element.children().stream().anyMatch(child -> usesNamespace(child, namespace));
    }

    private static void writeElement(XMLStreamWriter xml, HksSoapElement element) throws XMLStreamException {
        String namespace = element.namespace();
        String prefix = namespace == null || namespace.isBlank() ? "a"
                : namespace.equals(ARRAYS_NAMESPACE) ? "b"
                : namespace.equals(BILDIRIM_MODEL_NAMESPACE) ? "c" : "a";
        String effectiveNamespace = namespace == null || namespace.isBlank()
                ? xml.getNamespaceContext().getNamespaceURI("a") : namespace;
        boolean declareNamespace = !effectiveNamespace.equals(xml.getNamespaceContext().getNamespaceURI(prefix));
        xml.writeStartElement(prefix, element.name(), effectiveNamespace);
        if (declareNamespace) {
            xml.writeNamespace(prefix, effectiveNamespace);
        }
        if (element.nil()) {
            xml.writeAttribute("i", XSI_NAMESPACE, "nil", "true");
        } else if (element.value() != null) {
            xml.writeCharacters(element.value());
        } else {
            for (HksSoapElement child : element.children()) writeElement(xml, child);
        }
        xml.writeEndElement();
    }

    private static void writeText(XMLStreamWriter xml, String name, String value) throws XMLStreamException {
        xml.writeStartElement("", name, HksService.WEB_SERVICES_NAMESPACE);
        xml.writeCharacters(value);
        xml.writeEndElement();
    }
}
