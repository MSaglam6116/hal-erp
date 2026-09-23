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
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/**
 * Exercises the V46 hks_kunye_allocations schema directly over JDBC: composite tenant foreign
 * keys to hks_accounts/hks_kunyes, the sale_item tenant-scope trigger (sale_items has no
 * organization_id column of its own), the at-most-one-occupying-allocation partial unique index,
 * quantity/unit/review/confirmation/release CHECK constraints, and that audit_events now accepts
 * HKS_KUNYE_ALLOCATION.
 *
 * <p>Every insert into hks_kunye_allocations fires enforce_hks_kunye_allocation_scope(), whose
 * body queries "sale_items"/"sales" unqualified - exactly like the V30 business-number trigger
 * (see HksLotAssociationConstraintPostgresTests) - so it resolves those names against the calling
 * session's search_path, not the schema the outer INSERT statement was qualified against. Every
 * insert into hks_kunye_allocations must therefore run with search_path pointed at this test's
 * isolated schema, via {@link #executeAsIsolatedSchema}.</p>
 */
@SpringBootTest
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class HksKunyeAllocationConstraintPostgresTests {
    private static final String SCHEMA = "hks_kunye_alloc_constraints_" + UUID.randomUUID().toString().replace("-", "");
    @Autowired DataSource dataSource;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactionManager;

    private UUID orgA;
    private UUID orgB;
    private UUID accountA;
    private UUID accountBOtherOrg;
    private UUID userA;
    private UUID kunyeA;
    private UUID kunyeOtherAccount;
    private UUID saleItemA;

    @DynamicPropertySource static void isolated(DynamicPropertyRegistry properties) {
        properties.add("spring.flyway.schemas", () -> SCHEMA);
        properties.add("spring.flyway.default-schema", () -> SCHEMA);
        properties.add("spring.jpa.properties.hibernate.default_schema", () -> SCHEMA);
        properties.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        properties.add("spring.datasource.hikari.connection-init-sql", () -> "SET search_path TO public");
    }

    @BeforeAll void seedTenantsAndSaleItems() {
        orgA = UUID.randomUUID();
        orgB = UUID.randomUUID();
        insertOrganization(orgA, "Kunye Alloc Org A", "KUNYEALLOCORGA");
        insertOrganization(orgB, "Kunye Alloc Org B", "KUNYEALLOCORGB");
        accountA = UUID.randomUUID();
        accountBOtherOrg = UUID.randomUUID();
        insertHksAccount(accountA, orgA);
        insertHksAccount(accountBOtherOrg, orgB);
        userA = UUID.randomUUID();
        jdbc.update("insert into " + SCHEMA + ".app_users(id,organization_id,username,password_hash,first_name,last_name,active,security_version,created_at,updated_at) "
                + "values(?,?,?,?,?,?,true,0,now(),now())", userA, orgA, "kunye-alloc-test-user", "x", "Alloc", "Tester");
        kunyeA = insertKunye(orgA, accountA, "K-ALLOC-A");
        kunyeOtherAccount = insertKunye(orgB, accountBOtherOrg, "K-ALLOC-B");
        saleItemA = insertSaleItemFixture(orgA, "SALEALLOC-A");
    }

    @Test void rejectsAllocationWhoseAccountBelongsToAnotherOrganization() {
        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> insertAllocation(id, orgA, accountBOtherOrg, kunyeA, saleItemA, "10.000", "KG", "RESERVED"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(count("select count(*) from " + SCHEMA + ".hks_kunye_allocations where id=?", id)).isZero();
    }

    @Test void rejectsAllocationWhoseKunyeBelongsToAnotherAccount() {
        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> insertAllocation(id, orgA, accountA, kunyeOtherAccount, saleItemA, "10.000", "KG", "RESERVED"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(count("select count(*) from " + SCHEMA + ".hks_kunye_allocations where id=?", id)).isZero();
    }

    @Test void rejectsAllocationWhoseSaleItemBelongsToAnotherOrganization() {
        UUID foreignSaleItem = insertSaleItemFixture(orgB, "SALEALLOC-B");
        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> insertAllocation(id, orgA, accountA, kunyeA, foreignSaleItem, "10.000", "KG", "RESERVED"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(count("select count(*) from " + SCHEMA + ".hks_kunye_allocations where id=?", id)).isZero();
    }

    @Test void enforcesAtMostOneOccupyingAllocationPerKunyeAndSaleItemButAllowsHistory() {
        // Dedicated künye so this test's outcome never depends on execution order against other
        // tests in this class that also insert an occupying row for kunyeA/saleItemA.
        UUID dedicatedKunye = insertKunye(orgA, accountA, "K-ALLOC-DEDICATED");
        UUID first = UUID.randomUUID();
        insertAllocation(first, orgA, accountA, dedicatedKunye, saleItemA, "5.000", "KG", "RESERVED");
        UUID duplicate = UUID.randomUUID();
        assertThatThrownBy(() -> insertAllocation(duplicate, orgA, accountA, dedicatedKunye, saleItemA, "3.000", "KG", "CONFIRMED"))
                .isInstanceOf(DataIntegrityViolationException.class);

        // The trigger fires on UPDATE too (BEFORE INSERT OR UPDATE), so this also needs search_path
        // pointed at the isolated schema.
        executeAsIsolatedSchema(() -> jdbc.update("update hks_kunye_allocations set status='RELEASED',released_at=now(),"
                + "released_by_user_id=?,release_reason=? where id=?", userA, "Test release reason", first));
        UUID replacement = UUID.randomUUID();
        insertAllocation(replacement, orgA, accountA, dedicatedKunye, saleItemA, "5.000", "KG", "RESERVED");
        assertThat(count("select count(*) from " + SCHEMA + ".hks_kunye_allocations where id=? and status='RELEASED'", first)).isEqualTo(1);
        assertThat(count("select count(*) from " + SCHEMA + ".hks_kunye_allocations where kunye_id=? and sale_item_id=?",
                dedicatedKunye, saleItemA)).isEqualTo(2);
    }

    @Test void rejectsNonPositiveQuantityAndInvalidUnit() {
        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> insertAllocation(id, orgA, accountA, kunyeA, saleItemA, "0", "KG", "RESERVED"))
                .isInstanceOf(DataIntegrityViolationException.class);
        UUID id2 = UUID.randomUUID();
        assertThatThrownBy(() -> insertAllocation(id2, orgA, accountA, kunyeA, saleItemA, "5.000", "LITER", "RESERVED"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test void rejectsRequiresReviewRowWithoutReviewReason() {
        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> executeAsIsolatedSchema(() -> jdbc.update("insert into hks_kunye_allocations("
                        + "id,organization_id,account_id,sale_item_id,kunye_id,allocated_quantity,allocated_unit,status,"
                        + "created_by_user_id,created_at,updated_at) values(?,?,?,?,?,5.000,'KG','REQUIRES_REVIEW',?,now(),now())",
                id, orgA, accountA, saleItemA, kunyeA, userA)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test void rejectsConfirmedRowWithoutConfirmedAt() {
        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> executeAsIsolatedSchema(() -> jdbc.update("insert into hks_kunye_allocations("
                        + "id,organization_id,account_id,sale_item_id,kunye_id,allocated_quantity,allocated_unit,status,"
                        + "created_by_user_id,created_at,updated_at) values(?,?,?,?,?,5.000,'KG','CONFIRMED',?,now(),now())",
                id, orgA, accountA, saleItemA, kunyeA, userA)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test void rejectsReleasedRowWithoutReleaseEvidence() {
        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> executeAsIsolatedSchema(() -> jdbc.update("insert into hks_kunye_allocations("
                        + "id,organization_id,account_id,sale_item_id,kunye_id,allocated_quantity,allocated_unit,status,"
                        + "created_by_user_id,created_at,updated_at) values(?,?,?,?,?,5.000,'KG','RELEASED',?,now(),now())",
                id, orgA, accountA, saleItemA, kunyeA, userA)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test void validRowRoundTripsAndAuditEventsAcceptHksKunyeAllocationEntityType() {
        UUID id = UUID.randomUUID();
        insertAllocation(id, orgA, accountA, kunyeA, saleItemA, "7.500", "KG", "RESERVED");
        assertThat(count("select count(*) from " + SCHEMA + ".hks_kunye_allocations where id=? and status='RESERVED'", id)).isEqualTo(1);

        UUID auditId = UUID.randomUUID();
        jdbc.update("insert into " + SCHEMA + ".audit_events(id,organization_id,entity_type,entity_id,action,occurred_at) "
                + "values(?,?,'HKS_KUNYE_ALLOCATION',?,'CREATE',now())", auditId, orgA, id);
        assertThat(count("select count(*) from " + SCHEMA + ".audit_events where id=?", auditId)).isEqualTo(1);
    }

    @AfterAll void cleanDisposableSchema() {
        if (!SCHEMA.matches("hks_kunye_alloc_constraints_[a-f0-9]{32}")) throw new IllegalStateException("Unsafe test schema");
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
        // customers and sales are both governed by the same V30 business-number trigger as
        // lots/stock_adjustments (see HksLotAssociationConstraintPostgresTests): the trigger
        // function's body resolves "business_number_sequences"/"organizations" unqualified
        // against the calling session's search_path, which is pinned to "public" on this pooled
        // connection. Point search_path at this test's isolated schema for the duration of these
        // inserts so the trigger resolves against this schema's own tables instead.
        new TransactionTemplate(transactionManager).execute(status -> {
            jdbc.execute("SET LOCAL search_path TO " + SCHEMA);
            jdbc.update("insert into customers(id,organization_id,customer_type,name,active,created_at,updated_at) "
                    + "values(?,?,'COMPANY',?,true,now(),now())", customerId, organizationId, "Customer " + label);
            jdbc.update("insert into sales(id,organization_id,company_id,branch_id,customer_id,sale_date,status,"
                    + "subtotal,total_amount,created_at,updated_at) "
                    + "values(?,?,?,?,?,current_date,'DRAFT',100.00,100.00,now(),now())",
                    saleId, organizationId, companyId, branchId, customerId);
            jdbc.update("insert into sale_items(id,sale_id,product_id,quantity,unit,unit_price,line_total) "
                    + "values(?,?,?,10.000,'KG',10.0000,100.00)", saleItemId, saleId, productId);
            return null;
        });
        return saleItemId;
    }

    private void insertAllocation(UUID id, UUID organizationId, UUID accountId, UUID kunyeId, UUID saleItemId,
            String quantity, String unit, String status) {
        boolean terminal = "RELEASED".equals(status) || "REVERSED".equals(status);
        boolean confirmedLike = "CONFIRMED".equals(status) || "REVERSED".equals(status);
        executeAsIsolatedSchema(() -> {
            if (terminal) {
                jdbc.update("insert into hks_kunye_allocations("
                        + "id,organization_id,account_id,sale_item_id,kunye_id,allocated_quantity,allocated_unit,status,"
                        + "confirmed_at,released_at,released_by_user_id,release_reason,created_by_user_id,created_at,updated_at) "
                        + "values(?,?,?,?,?,?,?,?,?,now(),?,?,?,now(),now())",
                        id, organizationId, accountId, saleItemId, kunyeId, new BigDecimal(quantity), unit, status,
                        confirmedLike ? java.sql.Timestamp.from(java.time.Instant.now()) : null, userA, "Test reason", userA);
            } else if (confirmedLike) {
                jdbc.update("insert into hks_kunye_allocations("
                        + "id,organization_id,account_id,sale_item_id,kunye_id,allocated_quantity,allocated_unit,status,"
                        + "confirmed_at,created_by_user_id,created_at,updated_at) "
                        + "values(?,?,?,?,?,?,?,?,now(),?,now(),now())",
                        id, organizationId, accountId, saleItemId, kunyeId, new BigDecimal(quantity), unit, status, userA);
            } else {
                jdbc.update("insert into hks_kunye_allocations("
                        + "id,organization_id,account_id,sale_item_id,kunye_id,allocated_quantity,allocated_unit,status,"
                        + "created_by_user_id,created_at,updated_at) "
                        + "values(?,?,?,?,?,?,?,?,?,now(),now())",
                        id, organizationId, accountId, saleItemId, kunyeId, new BigDecimal(quantity), unit, status, userA);
            }
        });
    }

    /**
     * Runs {@code work} with search_path pointed at this test's isolated schema for the duration
     * of one transaction, so that enforce_hks_kunye_allocation_scope()'s unqualified
     * sale_items/sales lookups resolve here instead of against "public" (the pooled connection's
     * default search_path - see {@link #isolated}). Mirrors
     * PreHksRemediationPostgresTests.transaction() and the identical fix already applied to
     * insertSaleItemFixture() above and to HksLotAssociationConstraintPostgresTests.
     */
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
