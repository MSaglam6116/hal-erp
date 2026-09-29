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
import java.util.Base64;
import java.util.List;
import java.util.regex.Pattern;

/** Validates operation-specific Izibiz SOAP evidence before producing adapter-facing result values. */
final class IzibizSoapResponseParser {
    private static final String SOAP_NS = "http://schemas.xmlsoap.org/soap/envelope/";
    private static final String WSDL_NS = "http://schemas.i2i.com/ei/wsdl";
    private static final String ARCHIVE_WSDL_NS = "http://schemas.i2i.com/ei/wsdl/archive";
    private static final Pattern INVOICE_ID = Pattern.compile("[A-Z0-9]{16}");
    private static final Pattern INVOICE_UUID = Pattern.compile(
            "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");
    private static final Pattern TAX_IDENTIFIER = Pattern.compile("\\d{10,11}");
    private static final Pattern STATUS_CODE = Pattern.compile("[A-Za-z0-9._:-]{1,10}");
    private static final Pattern SAFE_REMOTE_CODE = Pattern.compile("[A-Za-z0-9._:-]{1,100}");
    private static final int MAX_DIAGNOSTIC_LENGTH = 300;

    IzibizLoginResult parseLogin(byte[] body) {
        Element wrapper = parseWrapper(body, "LoginResponse", WSDL_NS);
        rejectErrorType(wrapper);
        return new IzibizLoginResult(requiredText(wrapper, "SESSION_ID", "session ID", 512));
    }

    IzibizSendInvoiceResult parseSendInvoice(byte[] body) {
        Element wrapper = parseWrapper(body, "SendInvoiceResponse", WSDL_NS);
        rejectErrorType(wrapper);
        return new IzibizSendInvoiceResult(requiredPattern(wrapper, "INVOICE_ID", "invoice ID", INVOICE_ID));
    }

    IzibizInvoiceStatusResult parseGetInvoiceStatus(byte[] body) {
        Element wrapper = parseWrapper(body, "GetInvoiceStatusResponse", WSDL_NS);
        rejectErrorType(wrapper);
        Element status = requiredSingleDirect(wrapper, "INVOICE_STATUS", "invoice status");
        String id = requiredAttribute(status, "ID", "invoice status ID", INVOICE_ID);
        String uuid = requiredAttribute(status, "UUID", "invoice status UUID", INVOICE_UUID);
        return new IzibizInvoiceStatusResult(id, uuid,
                requiredText(status, "STATUS", "invoice status value", 100),
                optionalText(status, "STATUS_DESCRIPTION", "invoice status description", 300),
                optionalPattern(status, "GIB_STATUS_CODE", "GİB status code", STATUS_CODE),
                optionalText(status, "GIB_STATUS_DESCRIPTION", "GİB status description", 300),
                optionalText(status, "DIRECTION", "invoice direction", 20));
    }

    IzibizInvoiceResult parseGetInvoice(byte[] body) {
        Element wrapper = parseWrapper(body, "GetInvoiceResponse", WSDL_NS);
        rejectErrorType(wrapper);
        List<Element> invoiceElements = directChildrenNamed(wrapper, "INVOICE");
        if (invoiceElements.isEmpty()) throw malformed("GetInvoiceResponse did not contain an INVOICE");
        List<IzibizInvoiceResult.Entry> entries = new ArrayList<>();
        for (Element invoice : invoiceElements) {
            String id = requiredAttribute(invoice, "ID", "invoice ID", INVOICE_ID);
            String uuid = requiredAttribute(invoice, "UUID", "invoice UUID", INVOICE_UUID);
            Element header = requiredSingleDirect(invoice, "HEADER", "invoice header");
            String content = requiredText(invoice, "CONTENT", "invoice content", 5_000_000);
            try {
                Base64.getMimeDecoder().decode(content);
            } catch (IllegalArgumentException exception) {
                throw malformed("GetInvoiceResponse contained invalid Base64 invoice content");
            }
            entries.add(new IzibizInvoiceResult.Entry(id, uuid,
                    requiredText(header, "STATUS", "invoice header status", 100),
                    optionalText(header, "STATUS_DESCRIPTION", "invoice status description", 300),
                    optionalPattern(header, "GIB_STATUS_CODE", "GİB status code", STATUS_CODE),
                    optionalText(header, "GIB_STATUS_DESCRIPTION", "GİB status description", 300), content));
        }
        return new IzibizInvoiceResult(List.copyOf(entries));
    }

    IzibizCheckUserResult parseCheckUser(byte[] body) {
        Element wrapper = parseWrapper(body, "CheckUserResponse", WSDL_NS);
        rejectErrorType(wrapper);
        List<Element> users = directChildrenNamed(wrapper, "USER");
        if (users.isEmpty()) return new IzibizCheckUserResult(false, null, null, null);
        if (users.size() != 1) throw malformed("CheckUserResponse contained ambiguous USER results");
        Element user = users.getFirst();
        return new IzibizCheckUserResult(true,
                requiredPattern(user, "IDENTIFIER", "taxpayer identifier", TAX_IDENTIFIER),
                requiredText(user, "ALIAS", "taxpayer alias", 200),
                optionalText(user, "TITLE", "taxpayer title", 250));
    }

    IzibizArchiveSendResult parseArchiveInvoiceExtended(byte[] body) {
        Element wrapper = parseWrapper(body, "ArchiveInvoiceExtendedResponse", ARCHIVE_WSDL_NS);
        rejectErrorType(wrapper);
        return new IzibizArchiveSendResult(
                requiredPattern(wrapper, "INVOICE_ID", "archive invoice ID", INVOICE_ID),
                requiredText(wrapper, "WEB_KEY", "archive web key", 200));
    }

    IzibizArchiveStatusResult parseGetEArchiveInvoiceStatus(byte[] body) {
        Element wrapper = parseWrapper(body, "GetEArchiveInvoiceStatusResponse", ARCHIVE_WSDL_NS);
        rejectErrorType(wrapper);
        Element invoice = requiredSingleDirect(wrapper, "INVOICE", "archive invoice");
        Element header = requiredSingleDirect(invoice, "HEADER", "archive invoice header");
        return new IzibizArchiveStatusResult(
                requiredPattern(header, "INVOICE_ID", "archive invoice ID", INVOICE_ID),
                requiredPattern(header, "UUID", "archive invoice UUID", INVOICE_UUID),
                requiredPattern(header, "STATUS", "archive status", STATUS_CODE),
                optionalText(header, "STATUS_DESC", "archive status description", 300),
                optionalText(header, "EMAIL_STATUS", "archive email status", 50),
                optionalText(header, "EMAIL_STATUS_DESC", "archive email status description", 300),
                optionalText(header, "WEB_KEY", "archive web key", 200));
    }

    void parseCancelEArchiveInvoice(byte[] body) {
        Element wrapper = parseWrapper(body, "CancelEArchiveInvoiceResponse", ARCHIVE_WSDL_NS);
        rejectErrorType(wrapper);
        // The repository fixture establishes an empty expected wrapper as success. No undocumented
        // nested success code is invented here; operation name/namespace and absence of ERROR_TYPE
        // are the locally verifiable evidence contract.
    }

    private static Element parseWrapper(byte[] body, String expectedName, String expectedNamespace) {
        Document document = parseDocument(body);
        Element envelope = document.getDocumentElement();
        if (!matches(envelope, "Envelope", SOAP_NS)) throw malformed("SOAP 1.1 Envelope is missing");
        Element soapBody = requiredSingleDirectExact(envelope, SOAP_NS, "Body", "SOAP Body");
        List<Element> responses = directElementChildren(soapBody);
        if (responses.isEmpty()) throw malformed("SOAP response wrapper is missing");
        if (responses.size() != 1) throw malformed("SOAP Body contained multiple response elements");
        Element response = responses.getFirst();
        if (matches(response, "Fault", SOAP_NS)) {
            String code = safeRemoteCode(optionalText(response, "faultcode", "SOAP fault code", 100));
            throw new IzibizIntegrationException(IzibizFailureCategory.SOAP_FAULT,
                    "Izibiz returned a SOAP fault", code, null);
        }
        if (!matches(response, expectedName, expectedNamespace)) {
            throw malformed("SOAP response wrapper did not match " + expectedName);
        }
        return response;
    }

    private static void rejectErrorType(Element wrapper) {
        Element error = optionalSingleDirect(wrapper, "ERROR_TYPE", "provider error");
        if (error == null) return;
        String code = safeRemoteCode(optionalText(error, "ERROR_CODE", "provider error code", 100));
        String description = safeDiagnostic(optionalText(error, "ERROR_SHORT_DES", "provider error description",
                5_000));
        throw new IzibizIntegrationException(IzibizFailureCategory.BUSINESS_ERROR,
                description == null ? "Izibiz rejected the request" : description, code, null);
    }

    private static Document parseDocument(byte[] body) {
        if (body == null || body.length == 0) throw malformed("SOAP response body is empty");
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

    private static Element requiredSingleDirect(Element parent, String localName, String label) {
        Element element = optionalSingleDirect(parent, localName, label);
        if (element == null) throw malformed("Response did not contain " + label);
        return element;
    }

    private static Element optionalSingleDirect(Element parent, String localName, String label) {
        List<Element> matches = directChildrenNamed(parent, localName);
        if (matches.size() > 1) throw malformed("Response contained multiple " + label + " values");
        return matches.isEmpty() ? null : matches.getFirst();
    }

    private static Element requiredSingleDirectExact(Element parent, String namespace, String localName, String label) {
        List<Element> elements = new ArrayList<>();
        for (Element child : directElementChildren(parent)) {
            if (matches(child, localName, namespace)) elements.add(child);
        }
        if (elements.size() != 1) throw malformed(label + " is missing or ambiguous");
        return elements.getFirst();
    }

    private static String requiredPattern(Element parent, String localName, String label, Pattern pattern) {
        String value = requiredText(parent, localName, label, 512);
        if (!pattern.matcher(value).matches()) throw malformed("Response contained invalid " + label);
        return value;
    }

    private static String optionalPattern(Element parent, String localName, String label, Pattern pattern) {
        String value = optionalText(parent, localName, label, 512);
        if (value != null && !pattern.matcher(value).matches()) {
            throw malformed("Response contained invalid " + label);
        }
        return value;
    }

    private static String requiredAttribute(Element element, String name, String label, Pattern pattern) {
        String value = element.getAttribute(name);
        if (value == null || value.isBlank() || !pattern.matcher(value.trim()).matches()) {
            throw malformed("Response contained invalid " + label);
        }
        return value.trim();
    }

    private static String requiredText(Element parent, String localName, String label, int maxLength) {
        String value = optionalText(parent, localName, label, maxLength);
        if (value == null) throw malformed("Response did not contain " + label);
        return value;
    }

    private static String optionalText(Element parent, String localName, String label, int maxLength) {
        Element element = optionalSingleDirect(parent, localName, label);
        if (element == null) return null;
        String value = element.getTextContent();
        if (value == null || value.isBlank()) return null;
        value = value.trim();
        if (value.length() > maxLength || containsDisallowedControl(value)) {
            throw malformed("Response contained invalid " + label);
        }
        return value;
    }

    private static List<Element> directChildrenNamed(Element parent, String localName) {
        List<Element> elements = new ArrayList<>();
        String parentNamespace = namespace(parent);
        for (Element child : directElementChildren(parent)) {
            String childNamespace = namespace(child);
            if (localName.equals(localName(child))
                    && (childNamespace.isEmpty() || childNamespace.equals(parentNamespace))) {
                elements.add(child);
            }
        }
        return elements;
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

    private static boolean matches(Element element, String localName, String namespace) {
        return localName.equals(localName(element)) && namespace.equals(namespace(element));
    }

    private static String safeDiagnostic(String value) {
        if (value == null) return null;
        String normalized = value.replaceAll("\\s+", " ").trim();
        if (normalized.isEmpty() || normalized.indexOf('<') >= 0 || normalized.indexOf('>') >= 0) return null;
        return normalized.length() <= MAX_DIAGNOSTIC_LENGTH
                ? normalized : normalized.substring(0, MAX_DIAGNOSTIC_LENGTH);
    }

    private static String safeRemoteCode(String value) {
        return value != null && SAFE_REMOTE_CODE.matcher(value).matches() ? value : null;
    }

    private static boolean containsDisallowedControl(String value) {
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            if (Character.isISOControl(character) && character != '\r' && character != '\n' && character != '\t') {
                return true;
            }
        }
        return false;
    }

    private static String localName(Element element) {
        return element.getLocalName() == null ? element.getNodeName() : element.getLocalName();
    }

    private static String namespace(Element element) {
        return element.getNamespaceURI() == null ? "" : element.getNamespaceURI();
    }

    private static IzibizIntegrationException malformed(String detail) {
        return new IzibizIntegrationException(IzibizFailureCategory.MALFORMED_RESPONSE,
                "Malformed Izibiz response: " + detail);
    }
}
