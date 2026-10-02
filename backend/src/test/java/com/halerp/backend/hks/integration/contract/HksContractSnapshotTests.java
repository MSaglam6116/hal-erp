package com.halerp.backend.hks.integration.contract;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathFactory;
import org.w3c.dom.Element;

import static org.assertj.core.api.Assertions.*;

class HksContractSnapshotTests {
    private static final Map<String, String> HASHES = Map.of(
            "BildirimService.wsdl", "7c980246e814a311edd1fbab9dcac321545b600e44bcf9fb1ab27989d791907d",
            "GenelService.wsdl", "8913f636eadc4a460f258f08e6d2da518bf16aa3d6a54fd592f6f7f844411e14",
            "UrunService.wsdl", "361be8200bf019c8724c7828ce95fb0d81408be4894e8118581d808c971d4316");

    @Test void pinnedWsdlBytesMatchReviewedPhaseZeroHashes() throws Exception {
        for (var expected : HASHES.entrySet()) {
            byte[] bytes = resource(expected.getKey());
            assertThat(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)))
                    .as(expected.getKey()).isEqualTo(expected.getValue());
        }
    }

    @Test void operationCatalogueHasReviewedCountsAndSingleWrite() {
        assertThat(HksOperation.values()).hasSize(24);
        assertThat(Arrays.stream(HksOperation.values()).filter(value -> value.classification() == HksOperationClassification.REFERENCE))
                .hasSize(14);
        assertThat(Arrays.stream(HksOperation.values()).filter(value -> value.classification() == HksOperationClassification.READ))
                .hasSize(9);
        assertThat(Arrays.stream(HksOperation.values()).filter(value -> value.classification() == HksOperationClassification.WRITE))
                .containsExactly(HksOperation.BILDIRIM_KAYDET);
    }

    @Test void everyReviewedOperationActionAndWrapperRemainInPinnedWsdl() throws Exception {
        Map<HksService, String> file = Map.of(HksService.BILDIRIM, "BildirimService.wsdl",
                HksService.GENEL, "GenelService.wsdl", HksService.URUN, "UrunService.wsdl");
        for (HksOperation operation : HksOperation.values()) {
            String wsdl = new String(resource(file.get(operation.service())), StandardCharsets.UTF_8);
            assertThat(wsdl).as(operation.operationName()).contains(operation.operationName(), operation.soapAction(),
                    operation.requestWrapper(), operation.responseWrapper());
        }
    }

    @Test void responseWrappersAreBoundToEachRequestedOperationOutputMessage() throws Exception {
        Map<HksService, String> files = Map.of(HksService.BILDIRIM, "BildirimService.wsdl",
                HksService.GENEL, "GenelService.wsdl", HksService.URUN, "UrunService.wsdl");
        var factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        var xpath = XPathFactory.newInstance().newXPath();
        for (HksOperation operation : HksOperation.values()) {
            var document = factory.newDocumentBuilder().parse(new java.io.ByteArrayInputStream(
                    resource(files.get(operation.service()))));
            String outputMessage = xpath.evaluate("/*[local-name()='definitions']/*[local-name()='portType']"
                    + "/*[local-name()='operation'][@name='" + operation.operationName()
                    + "']/*[local-name()='output']/@message", document);
            assertThat(outputMessage).as(operation.operationName()).isNotBlank();
            String messageName = outputMessage.substring(outputMessage.indexOf(':') + 1);
            var messages = document.getElementsByTagNameNS("http://schemas.xmlsoap.org/wsdl/", "message");
            Element message = null;
            for (int index = 0; index < messages.getLength(); index++) {
                Element candidate = (Element) messages.item(index);
                if (messageName.equals(candidate.getAttribute("name"))) message = candidate;
            }
            assertThat(message).as(operation.operationName()).isNotNull();
            var parts = message.getElementsByTagNameNS("http://schemas.xmlsoap.org/wsdl/", "part");
            assertThat(parts.getLength()).isEqualTo(1);
            Element part = (Element) parts.item(0);
            String element = part.getAttribute("element");
            assertThat(element.substring(element.indexOf(':') + 1)).isEqualTo(operation.responseWrapper());
            assertThat(part.lookupNamespaceURI(element.substring(0, element.indexOf(':'))))
                    .isEqualTo(HksService.WEB_SERVICES_NAMESPACE);
        }
    }

    @Test void commonAuthenticationBodyOrderIsPinnedForEveryRequestWrapper() throws Exception {
        for (String file : HASHES.keySet()) {
            String wsdl = new String(resource(file), StandardCharsets.UTF_8);
            int request = wsdl.indexOf("name=\"Istek\"");
            int password = wsdl.indexOf("name=\"Password\"", request);
            int servicePassword = wsdl.indexOf("name=\"ServicePassword\"", password);
            int username = wsdl.indexOf("name=\"UserName\"", servicePassword);
            assertThat(request).isGreaterThanOrEqualTo(0);
            assertThat(password).isGreaterThan(request);
            assertThat(servicePassword).isGreaterThan(password);
            assertThat(username).isGreaterThan(servicePassword);
        }
    }

    private static byte[] resource(String file) throws IOException {
        try (InputStream input = HksContractSnapshotTests.class.getResourceAsStream("/hks/wsdl/" + file)) {
            assertThat(input).as(file).isNotNull();
            return input.readAllBytes();
        }
    }
}
