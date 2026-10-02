package com.halerp.backend.hks.integration.soap;

import com.halerp.backend.hks.application.port.HksQueryGateway;
import com.halerp.backend.hks.integration.contract.HksOperation;
import com.halerp.backend.hks.integration.contract.HksService;
import org.w3c.dom.*;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;
import org.xml.sax.helpers.DefaultHandler;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.*;

public final class HksSoapResponseParser {
    private static final String XSI_NAMESPACE = "http://www.w3.org/2001/XMLSchema-instance";
    private final int maxItems;

    public HksSoapResponseParser(int maxItems) { this.maxItems = maxItems; }

    public HksSoapResponse parse(HksOperation operation, byte[] body, Duration latency) {
        Document document;
        try {
            DocumentBuilderFactory factory = secureFactory();
            var builder = factory.newDocumentBuilder();
            builder.setErrorHandler(new DefaultHandler() {
                @Override public void error(SAXParseException exception) throws SAXException { throw exception; }
                @Override public void fatalError(SAXParseException exception) throws SAXException { throw exception; }
            });
            document = builder.parse(new ByteArrayInputStream(body));
        } catch (ParserConfigurationException | SAXException | java.io.IOException exception) {
            throw new HksIntegrationException(HksFailureCategory.MALFORMED_RESPONSE,
                    "HKS returned an unreadable SOAP response", exception);
        }
        Element wrapper;
        try { wrapper = HksSoapEnvelope.payload(document.getDocumentElement()); }
        catch (IllegalArgumentException exception) { throw malformed(exception.getMessage()); }
        if (HksSoapEnvelope.named(wrapper, HksSoapEnvelope.NAMESPACE, "Fault")) {
            Element fault = wrapper;
            String code = directText(fault, "faultcode");
            throw new HksIntegrationException(HksFailureCategory.SOAP_FAULT,
                    "HKS returned a SOAP fault", code == null ? List.of() : List.of(code), null);
        }
        if (!HksSoapEnvelope.named(wrapper, HksService.WEB_SERVICES_NAMESPACE, operation.responseWrapper())) {
            throw malformed("Response wrapper does not match the requested operation");
        }
        List<String> envelopeErrors = descendantTexts(firstDirect(wrapper, "HataKodlari"), "HataKodu");
        String processCode = directText(wrapper, "IslemKodu");
        Element result = firstDirect(wrapper, "Sonuc");
        if (result != null && !HksSoapEnvelope.named(result, HksService.WEB_SERVICES_NAMESPACE, "Sonuc")) {
            throw malformed("Result namespace does not match the response wrapper");
        }
        if (result == null || isNil(result)) {
            if (!envelopeErrors.isEmpty()) throw businessError(envelopeErrors);
            throw new HksIntegrationException(HksFailureCategory.DATA_QUALITY_ERROR,
                    "HKS response did not contain a result");
        }
        String resultError = directText(result, "HataKodu");
        String resultMessage = directText(result, "Mesaj");
        if (!envelopeErrors.isEmpty()) throw businessError(envelopeErrors);
        if (resultError != null && !resultError.isBlank() && !"0".equals(resultError.trim())) {
            throw new HksIntegrationException(HksFailureCategory.TRANSPORT_SUCCESS_BUSINESS_ERROR,
                    "HKS rejected the read request", List.of(resultError.trim()), null);
        }

        Element collection = operation.resultCollection() == null ? null : firstDirect(result, operation.resultCollection());
        boolean collectionPresent = collection != null && !isNil(collection);
        List<HksQueryGateway.QueryRow> rows = new ArrayList<>();
        boolean truncated = false;
        if (collectionPresent) {
            for (Element rowElement : directElementChildren(collection)) {
                if (rows.size() == maxItems) { truncated = true; break; }
                if (isNil(rowElement)) {
                    throw new HksIntegrationException(HksFailureCategory.DATA_QUALITY_ERROR,
                            "HKS returned a nil collection entry");
                }
                rows.add(parseRow(operation, rowElement));
            }
        }
        return new HksSoapResponse(operation, envelopeErrors, processCode, resultError, resultMessage,
                rows, collectionPresent, truncated, sha256(body), body.length, latency);
    }

    private static HksQueryGateway.QueryRow parseRow(HksOperation operation, Element rowElement) {
        Map<String, HksQueryGateway.QueryValue> values = new LinkedHashMap<>();
        Set<String> expected = HksResponseSchema.fields(operation);
        for (Element field : directElementChildren(rowElement)) {
            String name = field.getLocalName() == null ? field.getNodeName() : field.getLocalName();
            if (!expected.contains(name)) {
                throw new HksIntegrationException(HksFailureCategory.DATA_QUALITY_ERROR,
                        "HKS returned an unexpected response field");
            }
            if (isNil(field)) {
                values.put(name, HksQueryGateway.QueryValue.nil());
                continue;
            }
            List<Element> nested = directElementChildren(field);
            String lexical = nested.isEmpty() ? field.getTextContent() : String.join(",", nested.stream()
                    .map(Element::getTextContent).toList());
            if (HksResponseSchema.decimal(name)) {
                values.put(name, HksQueryGateway.QueryValue.decimal(lexical, decimal(lexical)));
            } else {
                values.put(name, HksQueryGateway.QueryValue.text(lexical));
            }
        }
        String identity = firstValue(values, "KunyeNo", "MalinKunyeNo", "UniqueId", "TcKimlikVergiNo", "Id");
        return new HksQueryGateway.QueryRow(identity, values);
    }

    private static BigDecimal decimal(String lexical) {
        if (lexical == null || lexical.isBlank()
                || "NaN".equalsIgnoreCase(lexical) || "INF".equalsIgnoreCase(lexical)
                || "+INF".equalsIgnoreCase(lexical) || "-INF".equalsIgnoreCase(lexical)
                || "Infinity".equalsIgnoreCase(lexical) || "-Infinity".equalsIgnoreCase(lexical)) {
            throw new HksIntegrationException(HksFailureCategory.DATA_QUALITY_ERROR,
                    "HKS returned an invalid decimal value");
        }
        try { return new BigDecimal(lexical.trim()); }
        catch (NumberFormatException exception) {
            throw new HksIntegrationException(HksFailureCategory.DATA_QUALITY_ERROR,
                    "HKS returned an invalid decimal value", exception);
        }
    }

    private static String firstValue(Map<String, HksQueryGateway.QueryValue> values, String... names) {
        for (String name : names) {
            HksQueryGateway.QueryValue value = values.get(name);
            if (value != null && value.presence() == HksQueryGateway.ValuePresence.VALUE) return value.lexicalValue();
        }
        return null;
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

    private static HksIntegrationException malformed(String detail) {
        return new HksIntegrationException(HksFailureCategory.MALFORMED_RESPONSE, "Malformed HKS response: " + detail);
    }
    private static HksIntegrationException businessError(List<String> codes) {
        return new HksIntegrationException(HksFailureCategory.TRANSPORT_SUCCESS_BUSINESS_ERROR,
                "HKS rejected the read request", codes, null);
    }
    private static boolean isNil(Element element) {
        return "true".equalsIgnoreCase(element.getAttributeNS(XSI_NAMESPACE, "nil"));
    }
    private static Element firstDirect(Element parent, String localName) {
        if (parent == null) return null;
        Element match = null;
        for (Element child : directElementChildren(parent)) {
            String name = child.getLocalName() == null ? child.getNodeName() : child.getLocalName();
            if (localName.equals(name)) {
                if (match != null) throw malformed("Duplicate " + localName + " evidence");
                match = child;
            }
        }
        return match;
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
        return element == null || isNil(element) ? null : element.getTextContent();
    }
    private static List<String> descendantTexts(Element parent, String localName) {
        if (parent == null || isNil(parent)) return List.of();
        List<String> result = new ArrayList<>();
        NodeList all = parent.getElementsByTagNameNS("*", localName);
        for (int index = 0; index < all.getLength(); index++) {
            Element element = (Element) all.item(index);
            if (!isNil(element)) {
                String value = element.getTextContent();
                if (value != null && !value.isBlank()) result.add(value.trim());
            }
        }
        return List.copyOf(result);
    }
    private static String sha256(byte[] body) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(body)); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
}
