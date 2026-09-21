package com.halerp.backend.hks;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

class HksPhase2BoundaryTests {
    @Test void readOnlyHksCodeHasNoOperationalOrFinancialRepositoryDependency() throws Exception {
        String source = hksJavaSources();
        assertThat(source).doesNotContain(
                "GoodsReceiptRepository", "ConsignmentReceiptRepository", "LotRepository",
                "InventoryMovementRepository", "SaleRepository", "FinancialMovementRepository",
                "ProducerPaymentRepository", "CustomerCollectionRepository");
    }

    @Test void phaseThreeToFiveAggregatesAndWriteRuntimeDoNotExist() throws Exception {
        List<String> fileNames;
        try (var files = Files.walk(Path.of("src/main/java/com/halerp/backend/hks"))) {
            fileNames = files.filter(Files::isRegularFile).map(path -> path.getFileName().toString()).toList();
        }
        assertThat(fileNames).noneMatch(name -> name.startsWith("HksKunye")
                || name.startsWith("HksNotification") || name.startsWith("HksSubmissionAttempt")
                || name.contains("Outbox") || name.contains("Settlement") || name.contains("Rusum"));
        String source = hksJavaSources();
        assertThat(source).doesNotContain("implements HksCommandGateway", "BildirimKaydetController",
                "WebClient", "RestClient", "URLConnection");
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
}
