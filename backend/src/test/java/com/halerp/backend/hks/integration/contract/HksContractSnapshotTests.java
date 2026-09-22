package com.halerp.backend.hks.integration.contract;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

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
                    operation.requestWrapper());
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
