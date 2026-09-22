package com.halerp.backend.hks;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class HksPhase3ScopeTests {
    private static final Path MAIN = Path.of("src/main/java/com/halerp/backend/hks");
    private static final Path MIGRATION = Path.of("src/main/resources/db/migration/V42__hks_phase_3_incoming_goods.sql");

    @Test
    void phaseThreeContainsNoHksWriteOrReceiptCompletionPath() throws IOException {
        String source = sources();
        assertAll(
                () -> assertFalse(source.contains("BildirimServisBildirimKaydet")),
                () -> assertFalse(source.contains("HksCommandGatewayImpl")),
                () -> assertFalse(source.contains("goodsReceipts.complete")),
                () -> assertFalse(source.contains("consignmentReceipts.complete")),
                () -> assertFalse(source.contains("FinancialMovement")),
                () -> assertFalse(source.contains("InventoryMovement")));
    }

    @Test
    void migrationContainsOnlyReadObservationAndLocalDraftState() throws IOException {
        String sql = Files.readString(MIGRATION).toLowerCase(Locale.ROOT);
        assertAll(
                () -> assertTrue(sql.contains("hks_incoming_observations")),
                () -> assertTrue(sql.contains("inbound_shipment_drafts")),
                () -> assertFalse(sql.contains("create table hks_kunyes")),
                () -> assertFalse(sql.contains("create table hks_notification_outbox")),
                () -> assertFalse(sql.contains("create table hks_submission_attempt")),
                () -> assertFalse(sql.contains("create table hks_rusum_obligation")),
                () -> assertFalse(sql.contains("create table hks_settlement")),
                () -> assertFalse(sql.contains("create table hks_icmal")));
    }

    @Test
    void remoteEvidenceColumnsAreDatabaseProtectedFromUpdate() throws IOException {
        String sql = Files.readString(MIGRATION);
        assertTrue(sql.contains("prevent_hks_incoming_observation_update"));
        assertTrue(sql.contains("BEFORE UPDATE ON hks_incoming_observations"));
    }

    @Test
    void databaseAndRepositoryProtectOneTimeConcurrentConversion() throws IOException {
        String sql = Files.readString(MIGRATION);
        String repository = Files.readString(Path.of(
                "src/main/java/com/halerp/backend/hks/persistence/InboundShipmentDraftRepository.java"));
        assertAll(
                () -> assertTrue(sql.contains("uk_goods_receipts_inbound_draft")),
                () -> assertTrue(sql.contains("uk_consignment_receipts_inbound_draft")),
                () -> assertTrue(sql.contains("ck_inbound_draft_conversion")),
                () -> assertTrue(repository.contains("PESSIMISTIC_WRITE")));
    }

    private static String sources() throws IOException {
        try (Stream<Path> paths = Files.walk(MAIN)) {
            StringBuilder all = new StringBuilder();
            for (Path path : paths.filter(value -> value.toString().endsWith(".java")).toList()) {
                if (path.toString().contains("integration") || path.toString().contains("application\\port")) continue;
                all.append(Files.readString(path)).append('\n');
            }
            return all.toString();
        }
    }
}
