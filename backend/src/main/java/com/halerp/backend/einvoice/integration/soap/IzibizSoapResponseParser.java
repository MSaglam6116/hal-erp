package com.halerp.backend.einvoice.integration.soap;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;
import org.xml.sax.helpers.DefaultHandler;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

final class IzibizSoapResponseParser {

    IzibizLoginResult parseLogin(byte[] body) {
        Element wrapper = parseWrapper(body);
        rejectErrorType(wrapper);
        String sessionId = directText(wrapper, "SESSION_ID");
        if (sessionId == null || sessionId.isBlank()) {
            throw malformed("LoginResponse did not contain a SESSION_ID");
        }
        return new IzibizLoginResult(sessionId);
    }

    IzibizSendInvoiceResult parseSendInvoice(byte[] body) {
        Element wrapper = parseWrapper(body);
        rejectErrorType(wrapper);
        return new IzibizSendInvoiceResult(directText(wrapper, "INVOICE_ID"));
    }

    IzibizInvoiceStatusResult parseGetInvoiceStatus(byte[] body) {
        Element wrapper = parseWrapper(body);
        rejectErrorType(wrapper);
        Element status = firstDirect(wrapper, "INVOICE_STATUS");
        if (status == null) throw malformed("GetInvoiceStatusResponse did not contain INVOICE_STATUS");
        return new IzibizInvoiceStatusResult(
                status.getAttribute("ID"), status.getAttribute("UUID"),
                directText(status, "STATUS"), directText(status, "STATUS_DESCRIPTION"),
                directText(status, "GIB_STATUS_CODE"), directText(status, "GIB_STATUS_DESCRIPTION"),
                directText(status, "DIRECTION"));
    }

    IzibizInvoiceResult parseGetInvoice(byte[] body) {
        Element wrapper = parseWrapper(body);
        rejectErrorType(wrapper);
        List<IzibizInvoiceResult.Entry> entries = new ArrayList<>();
        for (Element invoice : directChildrenNamed(wrapper, "INVOICE")) {
            Element header = firstDirect(invoice, "HEADER");
            entries.add(new IzibizInvoiceResult.Entry(
                    invoice.getAttribute("ID"), invoice.getAttribute("UUID"),
                    header == null ? null : directText(header, "STATUS"),
                    header == null ? null : directText(header, "STATUS_DESCRIPTION"),
                    header == null ? null : directText(header, "GIB_STATUS_CODE"),
                    header == null ? null : directText(header, "GIB_STATUS_DESCRIPTION"),
                    directText(invoice, "CONTENT")));
        }
        return new IzibizInvoiceResult(entries);
    }

    IzibizCheckUserResult parseCheckUser(byte[] body) {
        Element wrapper = parseWrapper(body);
        rejectErrorType(wrapper);
        Element user = firstDirect(wrapper, "USER");
        if (user == null) return new IzibizCheckUserResult(false, null, null);
        return new IzibizCheckUserResult(true, directText(user, "ALIAS"), directText(user, "TITLE"));
    }

    IzibizArchiveSendResult parseArchiveInvoiceExtended(byte[] body) {
        Element wrapper = parseWrapper(body);
        rejectErrorType(wrapper);
        return new IzibizArchiveSendResult(directText(wrapper, "INVOICE_ID"), directText(wrapper, "WEB_KEY"));
    }

    IzibizArchiveStatusResult parseGetEArchiveInvoiceStatus(byte[] body) {
        Element wrapper = parseWrapper(body);
        rejectErrorType(wrapper);
        Element invoice = firstDirect(wrapper, "INVOICE");
        if (invoice == null) throw malformed("GetEArchiveInvoiceStatusResponse did not contain an INVOICE");
        Element header = firstDirect(invoice, "HEADER");
        if (header == null) throw malformed("GetEArchiveInvoiceStatusResponse INVOICE had no HEADER");
        return new IzibizArchiveStatusResult(directText(header, "INVOICE_ID"), directText(header, "UUID"),
                directText(header, "STATUS"), directText(header, "STATUS_DESC"),
                directText(header, "EMAIL_STATUS"), directText(header, "EMAIL_STATUS_DESC"),
                directText(header, "WEB_KEY"));
    }

    void parseCancelEArchiveInvoice(byte[] body) {
        rejectErrorType(parseWrapper(body));
    }

    private static Element parseWrapper(byte[] body) {
        Document document = parseDocument(body);
        Element envelope = document.getDocumentElement();
        Element soapBody = firstDirect(envelope, "Body");
        if (soapBody == null) throw malformed("SOAP Body is missing");
        Element fault = firstDirect(soapBody, "Fault");
        if (fault != null) {
            String code = directText(fault, "faultcode");
            throw new IzibizIntegrationException(IzibizFailureCategory.SOAP_FAULT,
                    "Izibiz returned a SOAP fault", code, null);
        }
        Element wrapper = firstElementChild(soapBody);
        if (wrapper == null) throw malformed("SOAP response wrapper is missing");
        return wrapper;
    }

    private static void rejectErrorType(Element wrapper) {
        Element error = firstDirect(wrapper, "ERROR_TYPE");
        if (error == null) return;
        String code = directText(error, "ERROR_CODE");
        String shortDescription = directText(error, "ERROR_SHORT_DES");
        throw new IzibizIntegrationException(IzibizFailureCategory.BUSINESS_ERROR,
                shortDescription == null ? "Izibiz rejected the request" : shortDescription, code, null);
    }

    private static Document parseDocument(byte[] body) {
        try {
            DocumentBuilderFactory factory = secureFactory();
            var builder = factory.newDocumentBuilder();
            builder.setErrorHandler(new DefaultHandler() {
                @Override public void error(SAXParseException exception) throws SAXException { throw exception; }
                @Override public void fatalError(SAXParseException exception) throws SAXException { throw exception; }
            });
            return builder.parse(new ByteArrayInputStream(body));
        } catch (ParserConfigurationException | SAXException | IOException exception) {
            throw new IzibizIntegrationException(IzibizFailureCategory.MALFORMED_RESPONSE,
                    "Izibiz returned an unreadable SOAP response", exception);
        }
    }

    private static DocumentBuilderFactory secureFactory() throws ParserConfigurationException {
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
        return factory;
    }

    private static IzibizIntegrationException malformed(String detail) {
        return new IzibizIntegrationException(IzibizFailureCategory.MALFORMED_RESPONSE, "Malformed Izibiz response: " + detail);
    }
    private static Element firstDirect(Element parent, String localName) {
        if (parent == null) return null;
        for (Element child : directElementChildren(parent)) {
            if (localName.equals(localName(child))) return child;
        }
        return null;
    }
    private static List<Element> directChildrenNamed(Element parent, String localName) {
        List<Element> matches = new ArrayList<>();
        for (Element child : directElementChildren(parent)) {
            if (localName.equals(localName(child))) matches.add(child);
        }
        return matches;
    }
    private static Element firstElementChild(Element parent) {
        List<Element> children = directElementChildren(parent);
        return children.isEmpty() ? null : children.getFirst();
    }
    private static List<Element> directElementChildren(Element parent) {
        List<Element> elements = new ArrayList<>();
        NodeList children = parent.getChildNodes();
        for (int index = 0; index < children.getLength(); index++) {
            Node node = children.item(index);
            if (node instanceof Element element) elements.add(element);
        }
        return elements;
    }
    private static String directText(Element parent, String localName) {
        Element element = firstDirect(parent, localName);
        return element == null ? null : element.getTextContent();
    }
    private static String localName(Element element) {
        return element.getLocalName() == null ? element.getNodeName() : element.getLocalName();
    }
}
