package com.halerp.backend.hks.integration.soap;

import com.halerp.backend.hks.application.port.HksCommandGateway;
import com.halerp.backend.hks.domain.HksDeliveryCertainty;
import com.halerp.backend.hks.domain.HksSubmissionOutcome;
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
import java.util.*;

public final class HksBildirimKaydetResponseParser {
    private static final String XSI = "http://www.w3.org/2001/XMLSchema-instance";

    public HksCommandGateway.CommandResult parse(byte[] body, int httpStatus) {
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
            throw new HksWriteException(HksDeliveryCertainty.MAY_HAVE_BEEN_SENT,
                    HksSubmissionOutcome.MALFORMED_RESPONSE, "HKS returned an unreadable write response",
                    httpStatus, List.of(), exception);
        }
        Element wrapper;
        try { wrapper = HksSoapEnvelope.payload(document.getDocumentElement()); }
        catch (IllegalArgumentException exception) { throw inconclusive(exception.getMessage(), httpStatus); }
        if (HksSoapEnvelope.named(wrapper, HksSoapEnvelope.NAMESPACE, "Fault")) {
            Element fault = wrapper;
            String code = text(fault, "faultcode");
            throw new HksWriteException(HksDeliveryCertainty.RESPONSE_RECEIVED, HksSubmissionOutcome.SOAP_FAULT,
                    "HKS returned a SOAP fault", httpStatus, code == null ? List.of() : List.of(code), null);
        }
        if (wrapper == null || !"BaseResponseMessageOf_ListOf_BildirimKayitCevap".equals(local(wrapper))
                || !"http://www.gtb.gov.tr//WebServices".equals(wrapper.getNamespaceURI())) {
            throw inconclusive("response wrapper is missing or unexpected", httpStatus);
        }
        String processCode = text(wrapper, "IslemKodu");
        List<String> envelopeCodes = envelopeCodes(direct(wrapper, "HataKodlari"));
        Element result = direct(wrapper, "Sonuc");
        if (result == null || nil(result)) {
            if (!envelopeCodes.isEmpty()) {
                return rejected(processCode, envelopeCodes, null, sha256(body), httpStatus);
            }
            throw inconclusive("write result is missing", httpStatus);
        }
        List<Element> items = elements(result);
        if (items.size() != 1 || nil(items.getFirst())
                || !"BildirimKayitCevap".equals(local(items.getFirst()))
                || !"http://schemas.datacontract.org/2004/07/GTB.HKS.Bildirim.ServiceContract"
                    .equals(items.getFirst().getNamespaceURI())) {
            throw inconclusive("write result must contain exactly one item", httpStatus);
        }
        Element item = items.getFirst();
        String itemCode = text(item, "HataKodu");
        if ((itemCode == null || itemCode.isBlank()) && envelopeCodes.isEmpty()) {
            throw inconclusive("write result has no conclusive item status", httpStatus);
        }
        List<String> codes = new ArrayList<>(envelopeCodes);
        if (itemCode != null && !itemCode.isBlank() && !"0".equals(itemCode.trim())) codes.add(itemCode.trim());
        String uniqueId = text(item, "UniqueId");
        String kunye = longEvidence(text(item, "YeniKunyeNo"));
        BigDecimal rusum = decimal(text(item, "RusumMiktari"));
        return new HksCommandGateway.CommandResult(codes.isEmpty() && "0".equals(itemCode.trim()), processCode, codes,
                itemCode, uniqueId, kunye, rusum, sha256(body), httpStatus);
    }

    private static HksCommandGateway.CommandResult rejected(String processCode, List<String> codes,
                                                              String itemCode, String hash, int status) {
        return new HksCommandGateway.CommandResult(false, processCode, codes, itemCode,
                null, null, null, hash, status);
    }

    private static HksWriteException inconclusive(String detail, int status) {
        return new HksWriteException(HksDeliveryCertainty.MAY_HAVE_BEEN_SENT,
                HksSubmissionOutcome.MALFORMED_RESPONSE, "Malformed HKS write response: " + detail,
                status, List.of(), null);
    }

    private static BigDecimal decimal(String lexical) {
        if (lexical == null || lexical.isBlank()) return null;
        String value = lexical.trim();
        if (Set.of("NaN", "INF", "+INF", "-INF", "Infinity", "+Infinity", "-Infinity").stream()
                .anyMatch(item -> item.equalsIgnoreCase(value))) {
            throw inconclusive("non-finite rüsum amount", 200);
        }
        try { return new BigDecimal(value); }
        catch (NumberFormatException exception) { throw inconclusive("invalid rüsum amount", 200); }
    }

    private static String longEvidence(String lexical) {
        if (lexical == null || lexical.isBlank()) return null;
        String value = lexical.trim();
        try { Long.parseLong(value); return value; }
        catch (NumberFormatException exception) { throw inconclusive("invalid künye identity", 200); }
    }

    private static List<String> envelopeCodes(Element errors) {
        if (errors == null || nil(errors)) return List.of();
        List<String> result = new ArrayList<>();
        NodeList nodes = errors.getElementsByTagNameNS("*", "HataKodu");
        for (int i = 0; i < nodes.getLength(); i++) {
            String value = nodes.item(i).getTextContent();
            if (value != null && !value.isBlank() && !"0".equals(value.trim())) result.add(value.trim());
        }
        if (result.isEmpty()) {
            nodes = errors.getElementsByTagNameNS("*", "ErrorCode");
            for (int i = 0; i < nodes.getLength(); i++) {
                String value = nodes.item(i).getTextContent();
                if (value != null && !value.isBlank() && !"0".equals(value.trim())) result.add(value.trim());
            }
        }
        return List.copyOf(result);
    }

    private static DocumentBuilderFactory secureFactory() throws ParserConfigurationException {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true); factory.setXIncludeAware(false); factory.setExpandEntityReferences(false);
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        return factory;
    }
    private static boolean nil(Element value) { return "true".equalsIgnoreCase(value.getAttributeNS(XSI, "nil")); }
    private static Element direct(Element parent, String name) {
        if (parent == null) return null;
        for (Element child : elements(parent)) if (name.equals(local(child))) return child;
        return null;
    }
    private static Element firstElement(Element parent) { List<Element> all = elements(parent); return all.isEmpty() ? null : all.getFirst(); }
    private static List<Element> elements(Element parent) {
        List<Element> result = new ArrayList<>(); NodeList nodes = parent.getChildNodes();
        for (int i = 0; i < nodes.getLength(); i++) if (nodes.item(i) instanceof Element element) result.add(element);
        return result;
    }
    private static String local(Element element) { return element.getLocalName() == null ? element.getNodeName() : element.getLocalName(); }
    private static String text(Element parent, String name) { Element value = direct(parent, name); return value == null || nil(value) ? null : value.getTextContent(); }
    private static String sha256(byte[] value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value)); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
}
