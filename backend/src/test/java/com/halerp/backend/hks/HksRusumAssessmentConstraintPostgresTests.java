package com.halerp.backend.hks;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/**
 * V49 (HKS Phase 5E): exercises hks_rusum_rate_schedules (global seed rows), the tenant-safe
 * composite FK from hks_rusum_assessments to hks_kunye_allocations, the CHECK constraints tying
 * outcome to its required companion columns, the unconditional at-most-one-per-allocation unique
 * index, and the trigger protecting the calculation snapshot from mutation - except for the single,
 * narrow, one-time in-place recalculation of a still-NEEDS_REVIEW row (see
 * protect_hks_rusum_assessment_calculation). Runs against an isolated schema migrated to the latest
 * version, never against {@code public}.
 */
@SpringBootTest
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class HksRusumAssessmentConstraintPostgresTests {
    private static final String SCHEMA = "hks_rusum_constraints_" + UUID.randomUUID().toString().replace("-", "");
    @Autowired DataSource dataSource;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactionManager;

    private UUID orgA;
    private UUID orgB;
    private UUID accountA;
    private UUID userA;

    @DynamicPropertySource static void isolated(DynamicPropertyRegistry properties) {
        properties.add("spring.flyway.schemas", () -> SCHEMA);
        properties.add("spring.flyway.default-schema", () -> SCHEMA);
        properties.add("spring.jpa.properties.hibernate.default_schema", () -> SCHEMA);
        properties.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        properties.add("spring.datasource.hikari.connection-init-sql", () -> "SET search_path TO public");
    }

    @BeforeAll void seedTenantAndAllocation() {
        orgA = UUID.randomUUID();
        orgB = UUID.randomUUID();
        insertOrganization(orgA, "Rusum Org A", "RUSUMORGA");
        insertOrganization(orgB, "Rusum Org B", "RUSUMORGB");
        accountA = UUID.randomUUID();
        insertHksAccount(accountA, orgA);
        userA = UUID.randomUUID();
        jdbc.update("insert into " + SCHEMA + ".app_users(id,organization_id,username,password_hash,first_name,last_name,active,security_version,created_at,updated_at) "
                + "values(?,?,?,?,?,?,true,0,now(),now())", userA, orgA, "rusum-test-user", "x", "Rusum", "Tester");
    }

    /**
     * A fresh CONFIRMED allocation for org A, fully backed by immutable physical lot-binding
     * evidence (required by V48's enforce_hks_sale_notification_confirmed_evidence() before any
     * hks_notifications row - of any status - may reference it), isolated per test so
     * uk_hks_rusum_assessment_allocation never collides across tests.
     */
    private UUID freshAllocationA(String label) {
        UUID kunye = insertKunye(orgA, accountA, "K-" + label);
        UUID lot = insertLot(orgA, label);
        UUID saleItem = insertSaleItemFixture(orgA, label);
        UUID physicalRow = insertPhysicalRow(saleItem, lot, "10.000");
        UUID allocation = insertConfirmedAllocation(orgA, accountA, kunye, saleItem, "10.000");
        insertBinding(orgA, accountA, allocation, physicalRow, "10.000");
        return allocation;
    }

    private UUID insertLot(UUID organizationId, String label) {
        UUID companyId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        UUID adjustmentId = UUID.randomUUID();
        jdbc.update("insert into " + SCHEMA + ".companies(id,organization_id,name,active,created_at,updated_at) "
                + "values(?,?,?,true,now(),now())", companyId, organizationId, "Lot Company " + label);
        jdbc.update("insert into " + SCHEMA + ".branches(id,company_id,name,code,city,active,created_at,updated_at) "
                + "values(?,?,?,?,?,true,now(),now())", branchId, companyId, "Lot Branch " + label, "LBR-" + label, "Test City");
        jdbc.update("insert into " + SCHEMA + ".products(id,organization_id,code,name,default_unit,active,search_text,created_at,updated_at) "
                + "values(?,?,?,?,?,true,?,now(),now())", productId, organizationId, "LPRD-" + label, "Lot Product " + label, "KG", "LOT PRODUCT " + label);
        UUID lotId = UUID.randomUUID();
        executeAsIsolatedSchema(() -> {
            jdbc.update("insert into stock_adjustments(id,organization_id,company_id,branch_id,product_id,"
                    + "adjustment_type,quantity,unit,reason,status,created_by_user_id,created_at) "
                    + "values(?,?,?,?,?,'ADJUSTMENT_IN',100.000,'KG','Rüsum test fixture','ACTIVE',?,now())",
                    adjustmentId, organizationId, companyId, branchId, productId, userA);
            jdbc.update("insert into lots(id,organization_id,company_id,branch_id,product_id,"
                    + "origin_type,acquisition_type,stock_adjustment_id,lot_number,received_quantity,unit,received_at,active) "
                    + "values(?,?,?,?,?,'STOCK_ADJUSTMENT','PURCHASE',?,?,100.000,'KG',now(),true)",
                    lotId, organizationId, companyId, branchId, productId, adjustmentId, "LOT-" + label);
        });
        return lotId;
    }

    private UUID insertPhysicalRow(UUID saleItemId, UUID lotId, String quantity) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into " + SCHEMA + ".sale_item_lot_allocations(id,sale_item_id,lot_id,quantity,created_at) "
                + "values(?,?,?,?,now())", id, saleItemId, lotId, new BigDecimal(quantity));
        return id;
    }

    private void insertBinding(UUID organizationId, UUID accountId, UUID kunyeAllocationId,
            UUID saleItemLotAllocationId, String boundQuantity) {
        UUID id = UUID.randomUUID();
        executeAsIsolatedSchema(() -> jdbc.update("insert into hks_kunye_allocation_lot_bindings("
                        + "id,organization_id,account_id,kunye_allocation_id,sale_item_lot_allocation_id,bound_quantity,created_at) "
                        + "values(?,?,?,?,?,?,now())",
                id, organizationId, accountId, kunyeAllocationId, saleItemLotAllocationId, new BigDecimal(boundQuantity)));
    }

    @Test void globalStatutoryBaseRatesAreSeeded() {
        assertThat(jdbc.queryForObject("select rate_percentage from " + SCHEMA + ".hks_rusum_rate_schedules "
                + "where sale_location='IN_HALL' and effective_to is null", BigDecimal.class))
                .isEqualByComparingTo("1.0000");
        assertThat(jdbc.queryForObject("select rate_percentage from " + SCHEMA + ".hks_rusum_rate_schedules "
                + "where sale_location='OUTSIDE_HALL' and effective_to is null", BigDecimal.class))
                .isEqualByComparingTo("2.0000");
    }

    @Test void seededRatesCarryAMandatoryVerificationNote() {
        String note = jdbc.queryForObject("select verification_note from " + SCHEMA + ".hks_rusum_rate_schedules "
                + "where sale_location='IN_HALL' and effective_to is null", String.class);
        assertThat(note).containsIgnoringCase("Cumhurbaşkanı Kararı");
    }

    @Test void rejectsChangingASeededRatesPercentage() {
        assertThatThrownBy(() -> jdbc.update("update " + SCHEMA + ".hks_rusum_rate_schedules "
                + "set rate_percentage=99.0000 where sale_location='IN_HALL' and effective_to is null"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test void rejectsChangingASeededRatesSourceCitationOrVerificationNote() {
        assertThatThrownBy(() -> jdbc.update("update " + SCHEMA + ".hks_rusum_rate_schedules "
                + "set verification_note='no longer honest' where sale_location='OUTSIDE_HALL' and effective_to is null"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test void rejectsDeletingASeededRateRow() {
        assertThatThrownBy(() -> jdbc.update("delete from " + SCHEMA + ".hks_rusum_rate_schedules "
                + "where sale_location='IN_HALL' and effective_to is null"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test void anOperatorCanCloseARatesEffectiveWindowWithoutEditingItsLegalFacts() {
        // A fresh, test-local row - never the shared seeded rows other tests in this class rely on.
        UUID id = UUID.randomUUID();
        jdbc.update("insert into " + SCHEMA + ".hks_rusum_rate_schedules("
                + "id,sale_location,rate_percentage,lab_discount_multiplier,effective_from,source_citation,verification_note,created_at) "
                + "values(?,'IN_HALL',1.5000,0.500,?,'test citation','test note',now())", id, LocalDate.of(2030, 1, 1));

        jdbc.update("update " + SCHEMA + ".hks_rusum_rate_schedules set effective_to=? where id=?",
                LocalDate.of(2030, 6, 30), id);

        assertThat(count("select count(*) from " + SCHEMA + ".hks_rusum_rate_schedules where id=? and effective_to=?",
                id, LocalDate.of(2030, 6, 30))).isEqualTo(1);
    }

    @Test void acceptsAValidCalculatedAssessment() {
        UUID allocation = freshAllocationA("RUSUM-VALID");
        UUID id = insertCalculatedAssessment(orgA, accountA, allocation, "1000.00", "10.00");
        assertThat(count("select count(*) from " + SCHEMA + ".hks_rusum_assessments where id=?", id)).isEqualTo(1);
    }

    @Test void rejectsASecondAssessmentForTheSameAllocation() {
        UUID allocation = freshAllocationA("RUSUM-DUP");
        insertCalculatedAssessment(orgA, accountA, allocation, "1000.00", "10.00");
        assertThatThrownBy(() -> insertCalculatedAssessment(orgA, accountA, allocation, "500.00", "5.00"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(count("select count(*) from " + SCHEMA + ".hks_rusum_assessments where kunye_allocation_id=?", allocation))
                .isEqualTo(1);
    }

    @Test void rejectsACalculatedOutcomeMissingItsRequiredCompanionColumns() {
        UUID allocation = freshAllocationA("RUSUM-INCOMPLETE");
        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> executeAsIsolatedSchema(() -> jdbc.update("insert into hks_rusum_assessments("
                        + "id,organization_id,account_id,kunye_allocation_id,outcome,status,created_at,updated_at) "
                        + "values(?,?,?,?,'CALCULATED','ACTIVE',now(),now())",
                id, orgA, accountA, allocation)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test void rejectsANotApplicableOutcomeWithTaxableAsItsExemptionReason() {
        UUID allocation = freshAllocationA("RUSUM-TAXABLE-EXEMPT");
        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> executeAsIsolatedSchema(() -> jdbc.update("insert into hks_rusum_assessments("
                        + "id,organization_id,account_id,kunye_allocation_id,outcome,exemption_reason,status,created_at,updated_at) "
                        + "values(?,?,?,?,'NOT_APPLICABLE','TAXABLE','ACTIVE',now(),now())",
                id, orgA, accountA, allocation)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test void rejectsAnAllocationThatBelongsToAnotherOrganization() {
        UUID foreignAccount = UUID.randomUUID();
        insertHksAccount(foreignAccount, orgB);
        UUID foreignKunye = insertKunye(orgB, foreignAccount, "K-RUSUM-B");
        UUID foreignSaleItem = insertSaleItemFixture(orgB, "RUSUM-B1");
        UUID foreignAllocation = insertConfirmedAllocation(orgB, foreignAccount, foreignKunye, foreignSaleItem, "10.000");
        UUID id = UUID.randomUUID();

        // organization_id=orgA declared, but the allocation actually belongs to orgB.
        assertThatThrownBy(() -> executeAsIsolatedSchema(() -> jdbc.update("insert into hks_rusum_assessments("
                        + "id,organization_id,account_id,kunye_allocation_id,outcome,exemption_reason,status,created_at,updated_at) "
                        + "values(?,?,?,?,'NOT_APPLICABLE','EXEMPT_EXPORT','ACTIVE',now(),now())",
                id, orgA, accountA, foreignAllocation)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test void reversalCanUpdateStatusButCalculationSnapshotIsImmutable() {
        UUID allocation = freshAllocationA("RUSUM-REVERSAL");
        UUID id = insertCalculatedAssessment(orgA, accountA, allocation, "1000.00", "10.00");

        executeAsIsolatedSchema(() -> jdbc.update("update hks_rusum_assessments set status='REVERSED',"
                + "reversed_at=now(),reversal_reason='sale cancelled' where id=?", id));
        assertThat(count("select count(*) from " + SCHEMA + ".hks_rusum_assessments where id=? and status='REVERSED'", id))
                .isEqualTo(1);

        assertThatThrownBy(() -> executeAsIsolatedSchema(() -> jdbc.update(
                "update hks_rusum_assessments set calculated_amount=999.99 where id=?", id)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test void acceptsTheReversalNeedsReviewStatus() {
        UUID allocation = freshAllocationA("RUSUM-REVIEW-STATUS");
        UUID id = insertCalculatedAssessment(orgA, accountA, allocation, "1000.00", "10.00");

        executeAsIsolatedSchema(() -> jdbc.update("update hks_rusum_assessments set status='REVERSAL_NEEDS_REVIEW',"
                + "reversed_at=now(),reversal_reason='official outcome uncertain' where id=?", id));

        assertThat(count("select count(*) from " + SCHEMA + ".hks_rusum_assessments where id=? and status='REVERSAL_NEEDS_REVIEW'", id))
                .isEqualTo(1);
    }

    @Test void rejectsReversalNeedsReviewStatusWithoutATimestampAndReason() {
        // REVERSAL_NEEDS_REVIEW is 21 characters - this also guards against a future regression of
        // the VARCHAR(20) truncation bug this table's status column originally shipped with.
        UUID allocation = freshAllocationA("RUSUM-REVIEW-STATUS-INCOMPLETE");
        UUID id = insertCalculatedAssessment(orgA, accountA, allocation, "1000.00", "10.00");

        assertThatThrownBy(() -> executeAsIsolatedSchema(() -> jdbc.update(
                "update hks_rusum_assessments set status='REVERSAL_NEEDS_REVIEW' where id=?", id)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test void officialConfirmationCanBeRecordedWithoutAReturnedFigure() {
        UUID allocation = freshAllocationA("RUSUM-OFFICIAL-NO-AMOUNT");
        UUID id = insertNeedsReviewAssessment(orgA, accountA, allocation);
        UUID notificationId = insertConfirmedSaleNotification(orgA, accountA, allocation);

        executeAsIsolatedSchema(() -> jdbc.update(
                "update hks_rusum_assessments set official_notification_id=?, official_amount_recorded_at=now() where id=?",
                notificationId, id));

        assertThat(count("select count(*) from " + SCHEMA + ".hks_rusum_assessments "
                + "where id=? and official_notification_id is not null and official_rusum_amount is null", id))
                .isEqualTo(1);
    }

    @Test void rejectsAnOfficialNotificationWithoutARecordedAtTimestamp() {
        UUID allocation = freshAllocationA("RUSUM-OFFICIAL-INCOMPLETE");
        UUID id = insertNeedsReviewAssessment(orgA, accountA, allocation);
        UUID notificationId = insertConfirmedSaleNotification(orgA, accountA, allocation);

        assertThatThrownBy(() -> executeAsIsolatedSchema(() -> jdbc.update(
                "update hks_rusum_assessments set official_notification_id=? where id=?", notificationId, id)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test void aNeedsReviewAssessmentCanBeRecalculatedInPlaceExactlyOnce() {
        UUID allocation = freshAllocationA("RUSUM-RECALC");
        UUID id = insertNeedsReviewAssessment(orgA, accountA, allocation);
        UUID rateScheduleId = jdbc.queryForObject("select id from " + SCHEMA + ".hks_rusum_rate_schedules "
                + "where sale_location='IN_HALL' and effective_to is null", UUID.class);

        executeAsIsolatedSchema(() -> jdbc.update("update hks_rusum_assessments set "
                + "outcome='CALCULATED', review_reason=null, sale_location='IN_HALL', taxable_base_amount=1000.00, "
                + "rate_percentage=1.0000, rate_schedule_id=?, calculated_amount=10.00, lab_discount_evaluated=false "
                + "where id=?", rateScheduleId, id));

        assertThat(count("select count(*) from " + SCHEMA + ".hks_rusum_assessments where id=? and outcome='CALCULATED'", id))
                .isEqualTo(1);

        // Now settled: a second attempt to change the calculation must be rejected.
        assertThatThrownBy(() -> executeAsIsolatedSchema(() -> jdbc.update(
                "update hks_rusum_assessments set calculated_amount=999.99 where id=?", id)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test void rejectsRewritingAStillNeedsReviewAssessmentInPlace() {
        UUID allocation = freshAllocationA("RUSUM-RECALC-STILL-REVIEW");
        UUID id = insertNeedsReviewAssessment(orgA, accountA, allocation);

        // Still NEEDS_REVIEW after "recomputation" (e.g. the classification is still missing) must
        // never be rewritten in place - the application's own contract is to leave the row untouched
        // in that case (see HksRusumCalculationService#recompute), and this is the DB-level backstop.
        assertThatThrownBy(() -> executeAsIsolatedSchema(() -> jdbc.update(
                "update hks_rusum_assessments set review_reason='a different reason now' where id=?", id)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private UUID insertConfirmedSaleNotification(UUID organizationId, UUID accountId, UUID kunyeAllocationId) {
        UUID id = UUID.randomUUID();
        UUID branchId = branchIdForAllocation(kunyeAllocationId);
        executeAsIsolatedSchema(() -> {
            jdbc.update("insert into hks_notifications("
                            + "id,organization_id,account_id,branch_id,source_type,source_id,command_version,"
                            + "business_command_key,payload_hash,mapping_snapshot_hash,payload_schema_version,"
                            + "payload_ciphertext,payload_nonce,payload_format_version,payload_key_version,"
                            + "status,approved_by_user_id,approved_at,attempt_count,confirmed_at,response_hash,created_by_user_id,created_at,updated_at) "
                            + "values(?,?,?,?,'SALE_KUNYE_ALLOCATION',?,1,?,?,?,1,?,?,1,1,'CONFIRMED',?,now(),1,now(),?,?,now(),now())",
                    id, organizationId, accountId, branchId, kunyeAllocationId, hex64("k" + id), hex64("p" + id), hex64("m" + id),
                    new byte[20], new byte[12], userA, hex64("r" + id), userA);
        });
        return id;
    }

    private UUID branchIdForAllocation(UUID kunyeAllocationId) {
        return jdbc.queryForObject("select s.branch_id from " + SCHEMA + ".hks_kunye_allocations ka "
                + "join " + SCHEMA + ".sale_items si on si.id = ka.sale_item_id "
                + "join " + SCHEMA + ".sales s on s.id = si.sale_id where ka.id=?", UUID.class, kunyeAllocationId);
    }

    /** A syntactically valid 64-hex-char stand-in hash; content never needs to be a real SHA-256 digest here. */
    private static String hex64(String seed) {
        String base = Integer.toHexString(Math.abs(seed.hashCode()));
        StringBuilder builder = new StringBuilder();
        while (builder.length() < 64) builder.append(base);
        return builder.substring(0, 64);
    }

    @AfterAll void cleanDisposableSchema() {
        if (!SCHEMA.matches("hks_rusum_constraints_[a-f0-9]{32}")) throw new IllegalStateException("Unsafe test schema");
        jdbc.execute("DROP SCHEMA IF EXISTS " + SCHEMA + " CASCADE");
    }

    private void insertOrganization(UUID id, String name, String code) {
        jdbc.update("insert into " + SCHEMA + ".organizations(id,name,code,active,created_at,updated_at) "
                + "values(?,?,?,true,now(),now())", id, name, code);
    }

    private void insertHksAccount(UUID id, UUID organizationId) {
        jdbc.update("insert into " + SCHEMA + ".hks_accounts("
                + "id,organization_id,label,credential_ciphertext,credential_nonce,"
                + "credential_format_version,credential_key_version,credentials_updated_at,created_at,updated_at) "
                + "values(?,?,?,?,?,1,1,now(),now(),now())",
                id, organizationId, "Account " + id, new byte[20], new byte[12]);
    }

    private UUID insertKunye(UUID organizationId, UUID accountId, String externalKunyeNo) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into " + SCHEMA + ".hks_kunyes("
                + "id,organization_id,account_id,external_kunye_no,status,first_observed_at,last_observed_at,created_at,updated_at) "
                + "values(?,?,?,?,'DISCOVERED',now(),now(),now(),now())",
                id, organizationId, accountId, externalKunyeNo);
        return id;
    }

    private UUID insertSaleItemFixture(UUID organizationId, String label) {
        UUID companyId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        UUID saleId = UUID.randomUUID();
        UUID saleItemId = UUID.randomUUID();
        jdbc.update("insert into " + SCHEMA + ".companies(id,organization_id,name,active,created_at,updated_at) "
                + "values(?,?,?,true,now(),now())", companyId, organizationId, "Company " + label);
        jdbc.update("insert into " + SCHEMA + ".branches(id,company_id,name,code,city,active,created_at,updated_at) "
                + "values(?,?,?,?,?,true,now(),now())", branchId, companyId, "Branch " + label, "BR-" + label, "Test City");
        jdbc.update("insert into " + SCHEMA + ".products(id,organization_id,code,name,default_unit,active,search_text,created_at,updated_at) "
                + "values(?,?,?,?,?,true,?,now(),now())", productId, organizationId, "PRD-" + label, "Product " + label, "KG", "PRODUCT " + label);
        new TransactionTemplate(transactionManager).execute(status -> {
            jdbc.execute("SET LOCAL search_path TO " + SCHEMA);
            jdbc.update("insert into customers(id,organization_id,customer_type,name,active,created_at,updated_at) "
                    + "values(?,?,'COMPANY',?,true,now(),now())", customerId, organizationId, "Customer " + label);
            jdbc.update("insert into sales(id,organization_id,company_id,branch_id,customer_id,sale_date,status,"
                    + "subtotal,total_amount,created_at,updated_at) "
                    + "values(?,?,?,?,?,current_date,'COMPLETED',100.00,100.00,now(),now())",
                    saleId, organizationId, companyId, branchId, customerId);
            jdbc.update("insert into sale_items(id,sale_id,product_id,quantity,unit,unit_price,line_total) "
                    + "values(?,?,?,10.000,'KG',100.0000,1000.00)", saleItemId, saleId, productId);
            return null;
        });
        return saleItemId;
    }

    private UUID insertConfirmedAllocation(UUID organizationId, UUID accountId, UUID kunyeId, UUID saleItemId, String quantity) {
        UUID id = UUID.randomUUID();
        executeAsIsolatedSchema(() -> jdbc.update("insert into hks_kunye_allocations("
                        + "id,organization_id,account_id,sale_item_id,kunye_id,allocated_quantity,allocated_unit,status,"
                        + "confirmed_at,created_by_user_id,created_at,updated_at) "
                        + "values(?,?,?,?,?,?,'KG','CONFIRMED',now(),?,now(),now())",
                id, organizationId, accountId, saleItemId, kunyeId, new BigDecimal(quantity), userA));
        return id;
    }

    private UUID insertCalculatedAssessment(UUID organizationId, UUID accountId, UUID kunyeAllocationId,
            String taxableBase, String amount) {
        UUID id = UUID.randomUUID();
        UUID rateScheduleId = jdbc.queryForObject("select id from " + SCHEMA + ".hks_rusum_rate_schedules "
                + "where sale_location='IN_HALL' and effective_to is null", UUID.class);
        executeAsIsolatedSchema(() -> jdbc.update("insert into hks_rusum_assessments("
                        + "id,organization_id,account_id,kunye_allocation_id,outcome,sale_location,taxable_base_amount,"
                        + "rate_percentage,rate_schedule_id,calculated_amount,lab_discount_evaluated,status,created_at,updated_at) "
                        + "values(?,?,?,?,'CALCULATED','IN_HALL',?,1.0000,?,?,false,'ACTIVE',now(),now())",
                id, organizationId, accountId, kunyeAllocationId, new BigDecimal(taxableBase), rateScheduleId,
                new BigDecimal(amount)));
        return id;
    }

    private UUID insertNeedsReviewAssessment(UUID organizationId, UUID accountId, UUID kunyeAllocationId) {
        UUID id = UUID.randomUUID();
        executeAsIsolatedSchema(() -> jdbc.update("insert into hks_rusum_assessments("
                        + "id,organization_id,account_id,kunye_allocation_id,outcome,review_reason,status,created_at,updated_at) "
                        + "values(?,?,?,?,'NEEDS_REVIEW','pending classification','ACTIVE',now(),now())",
                id, organizationId, accountId, kunyeAllocationId));
        return id;
    }

    private void executeAsIsolatedSchema(Runnable work) {
        new TransactionTemplate(transactionManager).execute(status -> {
            jdbc.execute("SET LOCAL search_path TO " + SCHEMA);
            work.run();
            return null;
        });
    }

    private Long count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Long.class, args);
    }
}
