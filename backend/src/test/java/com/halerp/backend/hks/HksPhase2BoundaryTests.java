package com.halerp.backend.hks;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

class HksPhase2BoundaryTests {
    @Test void phaseTwoReadAdapterHasNoOperationalOrFinancialRepositoryDependency() throws Exception {
        String source = readOnlySources();
        assertThat(source).doesNotContain(
                "GoodsReceiptRepository", "ConsignmentReceiptRepository", "LotRepository",
                "InventoryMovementRepository", "SaleRepository", "FinancialMovementRepository",
                "ProducerPaymentRepository", "CustomerCollectionRepository");
    }

    @Test void phaseTwoReadTransportStillBlocksWrites() throws Exception {
        // This test's original purpose was narrower than its old name suggested: not "no later HKS
        // phase exists yet" (Phases 3-5F have since intentionally introduced HksKunye,
        // HksLotAssociation, HksKunyeAllocation, HksNotification/BildirimKaydet dispatch, Phase 5E
        // rüsum assessment, and Phase 5F producer settlement - none of that is a security regression),
        // but that the Phase 2 read-only SOAP transport itself never gains write-dispatch capability.
        // That boundary is what remains tested here, unweakened: the read-only transport sources must
        // never implement a command gateway, a write controller, or reach out via a raw HTTP client,
        // and must always route through HksOperationGuard.
        String source = readOnlySources();
        assertThat(source).doesNotContain("implements HksCommandGateway", "BildirimKaydetController",
                "WebClient", "RestClient", "URLConnection");
        assertThat(source).contains("HksOperationGuard");
    }

    @Test void migrationAndConfigurationKeepPhaseTwoBoundaryAndFlywayValidation() throws Exception {
        String migration = Files.readString(Path.of("src/main/resources/db/migration/V41__hks_phase_2_read_only_core.sql"));
        assertThat(migration.toLowerCase()).doesNotContain("create table hks_kunye", "create table hks_notification",
                "create table hks_submission", "create table hks_outbox", "create table hks_rusum",
                "create table hks_settlement");
        String application = Files.readString(Path.of("src/main/resources/application.yaml"));
        assertThat(application).contains("ddl-auto: validate", "enabled: ${HALERP_HKS_TRANSPORT_ENABLED:false}");
    }

    private static String hksJavaSources() throws IOException {
        StringBuilder result = new StringBuilder();
        try (var files = Files.walk(Path.of("src/main/java/com/halerp/backend/hks"))) {
            for (Path path : files.filter(Files::isRegularFile).filter(path -> path.toString().endsWith(".java")).toList()) {
                result.append(Files.readString(path, StandardCharsets.UTF_8));
            }
        }
        return result.toString();
    }

    private static String readOnlySources() throws IOException {
        StringBuilder result = new StringBuilder();
        for (String name : List.of("HksReadOnlyTransport.java", "HksReadOnlySoapClient.java",
                "HksSoapGatewayAdapter.java", "HksSoapRequestFactory.java")) {
            result.append(Files.readString(Path.of("src/main/java/com/halerp/backend/hks/integration/soap", name),
                    StandardCharsets.UTF_8));
        }
        return result.toString();
    }
}
