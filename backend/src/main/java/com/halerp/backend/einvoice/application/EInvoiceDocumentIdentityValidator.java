package com.halerp.backend.einvoice.application;

import com.halerp.backend.einvoice.domain.EInvoiceDocumentType;
import org.springframework.stereotype.Component;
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
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Binds caller-supplied UBL-TR content to the server-owned account, receiver and submission
 * context. The original bytes are never included in an exception or log message.
 */
@Component
public class EInvoiceDocumentIdentityValidator {
    private static final String INVOICE_NS = "urn:oasis:names:specification:ubl:schema:xsd:Invoice-2";
    private static final String CAC_NS =
            "urn:oasis:names:specification:ubl:schema:xsd:CommonAggregateComponents-2";
    private static final String CBC_NS =
            "urn:oasis:names:specification:ubl:schema:xsd:CommonBasicComponents-2";
    private static final int MAX_UNCOMPRESSED_XML_BYTES = 6_000_000;
    private static final Pattern INVOICE_NUMBER = Pattern.compile("[A-Z0-9]{16}");
    private static final Pattern INVOICE_UUID = Pattern.compile(
            "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");
    private static final Set<String> LEGAL_ID_SCHEMES = Set.of("VKN", "TCKN");

    public ValidatedIdentity validate(byte[] suppliedContent, ExpectedIdentity expected) {
        if (suppliedContent == null || suppliedContent.length == 0) {
            throw invalid("Invoice content is empty");
        }
        Document document = parseDocument(extractXml(suppliedContent));
        Element invoice = document.getDocumentElement();
        if (!"Invoice".equals(invoice.getLocalName()) || !INVOICE_NS.equals(invoice.getNamespaceURI())) {
            throw invalid("Invoice content is not a UBL Invoice document");
        }

        String invoiceNumber = requiredDirectText(invoice, CBC_NS, "ID", "invoice number");
        if (!INVOICE_NUMBER.matcher(invoiceNumber).matches()) {
            throw invalid("Invoice content has an invalid invoice number");
        }
        String invoiceUuid = requiredDirectText(invoice, CBC_NS, "UUID", "invoice UUID");
        if (!INVOICE_UUID.matcher(invoiceUuid).matches()) {
            throw invalid("Invoice content has an invalid invoice UUID");
        }
        try {
            UUID.fromString(invoiceUuid);
        } catch (IllegalArgumentException exception) {
            throw invalid("Invoice content has an invalid invoice UUID");
        }

        if (expected.invoiceNumber() != null && !invoiceNumber.equals(expected.invoiceNumber())) {
            throw invalid("Invoice content identity does not match the requested invoice number");
        }
        if (expected.invoiceUuid() != null && !sameUuid(invoiceUuid, expected.invoiceUuid())) {
            throw invalid("Invoice content identity does not match the requested invoice UUID");
        }

        Element supplier = requiredDirect(invoice, CAC_NS, "AccountingSupplierParty", "supplier party");
        Element customer = requiredDirect(invoice, CAC_NS, "AccountingCustomerParty", "customer party");
        validateLegalIdentity(supplier, expected.senderIdentifier(), "supplier");
        validateLegalIdentity(customer, expected.receiverIdentifier(), "receiver");
        validateDocumentType(invoice, expected.documentType());
        validateReceiverMailbox(customer, expected.receiverAlias());

        return new ValidatedIdentity(invoiceNumber, invoiceUuid);
    }

    /** Reuses the same bounded ZIP extraction and XXE-safe parser for financial snapshot reading. */
    static Document readContent(byte[] content) { return parseDocument(extractXml(content)); }

    private static void validateLegalIdentity(Element partyContainer, String expectedIdentifier, String label) {
        Element party = requiredDirect(partyContainer, CAC_NS, "Party", label + " Party");
        List<String> identifiers = new ArrayList<>();
        for (Element identification : directChildren(party, CAC_NS, "PartyIdentification")) {
            Element id = optionalSingleDirect(identification, CBC_NS, "ID", label + " identity");
            if (id == null) continue;
            String scheme = normalizedAttribute(id, "schemeID");
            if (LEGAL_ID_SCHEMES.contains(scheme)) identifiers.add(requiredText(id, label + " identity"));
        }
        if (identifiers.size() != 1 || !identifiers.getFirst().equals(expectedIdentifier)) {
            throw invalid("Invoice content " + label + " legal identity does not match the authoritative context");
        }
        String expectedScheme = expectedIdentifier.length() == 11 ? "TCKN" : "VKN";
        Element legalId = legalIdentityElement(party);
        if (!expectedScheme.equals(normalizedAttribute(legalId, "schemeID"))) {
            throw invalid("Invoice content " + label + " identity scheme is inconsistent");
        }
    }

    private static Element legalIdentityElement(Element party) {
        Element match = null;
        for (Element identification : directChildren(party, CAC_NS, "PartyIdentification")) {
            Element id = optionalSingleDirect(identification, CBC_NS, "ID", "party identity");
            if (id != null && LEGAL_ID_SCHEMES.contains(normalizedAttribute(id, "schemeID"))) {
                if (match != null) throw invalid("Invoice content contains multiple legal identities for a party");
                match = id;
            }
        }
        if (match == null) throw invalid("Invoice content is missing a legal party identity");
        return match;
    }

    private static void validateDocumentType(Element invoice, EInvoiceDocumentType documentType) {
        String profileId = requiredDirectText(invoice, CBC_NS, "ProfileID", "profile ID")
                .toUpperCase(Locale.ROOT);
        boolean archiveProfile = "EARSIVFATURA".equals(profileId);
        if (documentType == EInvoiceDocumentType.EARSIV && !archiveProfile) {
            throw invalid("Invoice content profile does not match the e-Archive route");
        }
        if (documentType == EInvoiceDocumentType.EFATURA && archiveProfile) {
            throw invalid("Invoice content profile does not match the e-Invoice route");
        }
    }

    private static void validateReceiverMailbox(Element customerContainer, String authoritativeAlias) {
        // e-Archive has no GIB mailbox route in this flow; an EndpointID there is ordinary external
        // document content, while the legal receiver remains bound by VKN/TCKN above.
        if (authoritativeAlias == null) return;
        Element party = requiredDirect(customerContainer, CAC_NS, "Party", "customer Party");
        List<Element> endpointIds = directChildren(party, CBC_NS, "EndpointID");
        if (endpointIds.size() > 1) throw invalid("Invoice content contains multiple receiver mailboxes");
        if (endpointIds.isEmpty()) return;
        String suppliedAlias = requiredText(endpointIds.getFirst(), "receiver mailbox");
        if (!suppliedAlias.equals(authoritativeAlias)) {
            throw invalid("Invoice content receiver mailbox does not match the authoritative route");
        }
    }

    private static byte[] extractXml(byte[] content) {
        if (!isZip(content)) return content;
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(content));
             ByteArrayOutputStream xml = new ByteArrayOutputStream()) {
            ZipEntry selected = null;
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (entry.isDirectory()) continue;
                if (selected != null) throw invalid("Invoice ZIP must contain exactly one document");
                selected = entry;
                copyBounded(zip, xml);
            }
            if (selected == null || xml.size() == 0) throw invalid("Invoice ZIP contains no document");
            return xml.toByteArray();
        } catch (IOException exception) {
            throw invalid("Invoice ZIP could not be read");
        }
    }

    private static void copyBounded(ZipInputStream input, ByteArrayOutputStream output) throws IOException {
        byte[] buffer = new byte[8192];
        int total = 0;
        int read;
        while ((read = input.read(buffer)) != -1) {
            if (read == 0) continue;
            total += read;
            if (total > MAX_UNCOMPRESSED_XML_BYTES) {
                throw invalid("Invoice ZIP document exceeds the supported size");
            }
            output.write(buffer, 0, read);
        }
    }

    private static Document parseDocument(byte[] xml) {
        if (xml.length > MAX_UNCOMPRESSED_XML_BYTES) throw invalid("Invoice document exceeds the supported size");
        try {
            DocumentBuilderFactory factory = secureFactory();
            var builder = factory.newDocumentBuilder();
            builder.setErrorHandler(new DefaultHandler() {
                @Override public void error(SAXParseException exception) throws SAXException { throw exception; }
                @Override public void fatalError(SAXParseException exception) throws SAXException { throw exception; }
            });
            return builder.parse(new ByteArrayInputStream(xml));
        } catch (ParserConfigurationException | SAXException | IOException exception) {
            throw invalid("Invoice content is not readable XML");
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

    private static Element requiredDirect(Element parent, String namespace, String localName, String label) {
        Element element = optionalSingleDirect(parent, namespace, localName, label);
        if (element == null) throw invalid("Invoice content is missing " + label);
        return element;
    }

    private static String requiredDirectText(Element parent, String namespace, String localName, String label) {
        return requiredText(requiredDirect(parent, namespace, localName, label), label);
    }

    private static Element optionalSingleDirect(Element parent, String namespace, String localName, String label) {
        List<Element> matches = directChildren(parent, namespace, localName);
        if (matches.size() > 1) throw invalid("Invoice content contains multiple " + label + " values");
        return matches.isEmpty() ? null : matches.getFirst();
    }

    private static List<Element> directChildren(Element parent, String namespace, String localName) {
        List<Element> matches = new ArrayList<>();
        NodeList children = parent.getChildNodes();
        for (int index = 0; index < children.getLength(); index++) {
            Node node = children.item(index);
            if (node instanceof Element element && localName.equals(element.getLocalName())
                    && namespace.equals(element.getNamespaceURI())) {
                matches.add(element);
            }
        }
        return matches;
    }

    private static String requiredText(Element element, String label) {
        String value = element.getTextContent();
        if (value == null || value.isBlank()) throw invalid("Invoice content has an empty " + label);
        return value.trim();
    }

    private static String normalizedAttribute(Element element, String name) {
        return element.getAttribute(name).trim().toUpperCase(Locale.ROOT);
    }

    private static boolean sameUuid(String left, String right) {
        try {
            return UUID.fromString(left).equals(UUID.fromString(right));
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private static boolean isZip(byte[] content) {
        return content.length >= 4 && content[0] == 'P' && content[1] == 'K'
                && (content[2] == 3 || content[2] == 5 || content[2] == 7)
                && (content[3] == 4 || content[3] == 6 || content[3] == 8);
    }

    private static EInvoiceInvalidRequestException invalid(String safeMessage) {
        return new EInvoiceInvalidRequestException(safeMessage);
    }

    public record ExpectedIdentity(EInvoiceDocumentType documentType, String senderIdentifier,
                                   String receiverIdentifier, String receiverAlias,
                                   String invoiceNumber, String invoiceUuid) {
        public ExpectedIdentity {
            if (documentType == null || senderIdentifier == null || receiverIdentifier == null) {
                throw new IllegalArgumentException("Document identity context is incomplete");
            }
        }
    }

    public record ValidatedIdentity(String invoiceNumber, String invoiceUuid) {}
}
