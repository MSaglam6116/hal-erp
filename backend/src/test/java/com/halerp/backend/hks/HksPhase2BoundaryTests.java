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

    @Test void phaseFiveDPlusAggregatesRemainAbsentAndPhaseTwoReadTransportStillBlocksWrites() throws Exception {
        List<String> fileNames;
        try (var files = Files.walk(Path.of("src/main/java/com/halerp/backend/hks"))) {
            fileNames = files.filter(Files::isRegularFile).map(path -> path.getFileName().toString()).toList();
        }
        // Phase 5A introduced HksKunye, Phase 5B introduced HksLotAssociation, and Phase 5C
        // introduced HksKunyeAllocation (regulatory allocation to sale items). HKS sales write
        // notifications (5D), rüsum (5E) and settlement/icmal (5F) remain later work and must
        // still be absent, and no live HKS write dispatch may exist yet.
        assertThat(fileNames).noneMatch(name -> name.contains("Settlement") || name.contains("Rusum")
                || name.contains("Icmal"));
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
