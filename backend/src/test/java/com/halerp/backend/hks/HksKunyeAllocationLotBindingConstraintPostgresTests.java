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
 * Exercises the V47 hks_kunye_allocation_lot_bindings schema directly over JDBC: the composite
 * tenant foreign keys to hks_accounts/hks_kunye_allocations, the physical-row tenant-scope trigger
 * (sale_item_lot_allocations has no organization_id column of its own), the append-only
 * update/delete guard, the positive-quantity CHECK, and the at-most-one-binding-per-(allocation,
 * physical-row) unique constraint.
 *
 * <p>Every insert into hks_kunye_allocation_lot_bindings fires enforce_hks_kab_scope(), whose body
 * queries "sale_item_lot_allocations"/"sale_items"/"sales" unqualified - exactly like the V30
 * business-number trigger and V46's enforce_hks_kunye_allocation_scope() (see
 * HksKunyeAllocationConstraintPostgresTests) - so it resolves those names against the calling
 * session's search_path, not the schema the outer statement was qualified against. Every insert
 * here therefore runs with search_path pointed at this test's isolated schema, via
 * {@link #executeAsIsolatedSchema}.</p>
 */
@SpringBootTest
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class HksKunyeAllocationLotBindingConstraintPostgresTests {
    private static final String SCHEMA = "hks_kab_constraints_" + UUID.randomUUID().toString().replace("-", "");
    @Autowired DataSource dataSource;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactionManager;

    private UUID orgA;
    private UUID orgB;
    private UUID accountA;
    private UUID accountBOtherOrg;
    private UUID userA;
    private UUID kunyeA;
    private UUID lotA;
    private UUID saleItemA;
    private UUID physicalRowA;
    private UUID kunyeAllocationA;

    @DynamicPropertySource static void isolated(DynamicPropertyRegistry properties) {
        properties.add("spring.flyway.schemas", () -> SCHEMA);
        properties.add("spring.flyway.default-schema", () -> SCHEMA);
        properties.add("spring.jpa.properties.hibernate.default_schema", () -> SCHEMA);
        properties.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        properties.add("spring.datasource.hikari.connection-init-sql", () -> "SET search_path TO public");
    }

    @BeforeAll void seedTenantsAndPhysicalEvidence() {
        orgA = UUID.randomUUID();
        orgB = UUID.randomUUID();
        insertOrganization(orgA, "Kab Org A", "KABORGA");
        insertOrganization(orgB, "Kab Org B", "KABORGB");
        accountA = UUID.randomUUID();
        accountBOtherOrg = UUID.randomUUID();
        insertHksAccount(accountA, orgA);
        insertHksAccount(accountBOtherOrg, orgB);
        userA = UUID.randomUUID();
        jdbc.update("insert into " + SCHEMA + ".app_users(id,organization_id,username,password_hash,first_name,last_name,active,security_version,created_at,updated_at) "
                + "values(?,?,?,?,?,?,true,0,now(),now())", userA, orgA, "kab-test-user", "x", "Kab", "Tester");
        kunyeA = insertKunye(orgA, accountA, "K-KAB-A");
        lotA = insertLot(orgA, "LOTKAB-A");
        saleItemA = insertSaleItemFixture(orgA, "SALEKAB-A");
        physicalRowA = insertPhysicalRow(saleItemA, lotA, "10.000");
        kunyeAllocationA = insertKunyeAllocation(orgA, accountA, kunyeA, saleItemA, "10.000");
    }

    @Test void rejectsBindingWhosePhysicalRowBelongsToAnotherOrganization() {
        UUID foreignSaleItem = insertSaleItemFixture(orgB, "SALEKAB-B");
        UUID foreignLot = insertLot(orgB, "LOTKAB-B");
        UUID foreignPhysicalRow = insertPhysicalRow(foreignSaleItem, foreignLot, "10.000");
        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> insertBinding(id, orgA, accountA, kunyeAllocationA, foreignPhysicalRow, "5.000"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(count("select count(*) from " + SCHEMA + ".hks_kunye_allocation_lot_bindings where id=?", id)).isZero();
    }

    @Test void rejectsBindingWhoseAccountBelongsToAnotherOrganization() {
        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> insertBinding(id, orgA, accountBOtherOrg, kunyeAllocationA, physicalRowA, "5.000"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(count("select count(*) from " + SCHEMA + ".hks_kunye_allocation_lot_bindings where id=?", id)).isZero();
    }

    @Test void rejectsBindingWhoseKunyeAllocationBelongsToAnotherOrganization() {
        UUID foreignSaleItem = insertSaleItemFixture(orgB, "SALEKAB-C");
        UUID foreignKunye = insertKunye(orgB, accountBOtherOrg, "K-KAB-B");
        UUID foreignAllocation = insertKunyeAllocation(orgB, accountBOtherOrg, foreignKunye, foreignSaleItem, "10.000");
        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> insertBinding(id, orgA, accountA, foreignAllocation, physicalRowA, "5.000"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(count("select count(*) from " + SCHEMA + ".hks_kunye_allocation_lot_bindings where id=?", id)).isZero();
    }

    @Test void rejectsNonPositiveBoundQuantity() {
        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> insertBinding(id, orgA, accountA, kunyeAllocationA, physicalRowA, "0"))
                .isInstanceOf(DataIntegrityViolationException.class);
        UUID id2 = UUID.randomUUID();
        assertThatThrownBy(() -> insertBinding(id2, orgA, accountA, kunyeAllocationA, physicalRowA, "-1.000"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test void enforcesAtMostOneBindingPerAllocationAndPhysicalRow() {
        // Dedicated allocation/row pair so this test's outcome never depends on execution order
        // against other tests that also bind kunyeAllocationA/physicalRowA.
        UUID dedicatedSaleItem = insertSaleItemFixture(orgA, "SALEKAB-DEDICATED");
        UUID dedicatedRow = insertPhysicalRow(dedicatedSaleItem, lotA, "10.000");
        UUID dedicatedAllocation = insertKunyeAllocation(orgA, accountA, kunyeA, dedicatedSaleItem, "10.000");
        UUID first = UUID.randomUUID();
        insertBinding(first, orgA, accountA, dedicatedAllocation, dedicatedRow, "4.000");
        UUID duplicate = UUID.randomUUID();
        assertThatThrownBy(() -> insertBinding(duplicate, orgA, accountA, dedicatedAllocation, dedicatedRow, "6.000"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(count("select count(*) from " + SCHEMA + ".hks_kunye_allocation_lot_bindings "
                + "where kunye_allocation_id=? and sale_item_lot_allocation_id=?", dedicatedAllocation, dedicatedRow)).isEqualTo(1);
    }

    @Test void rejectsUpdateAndDeleteOfAnExistingBindingAsAppendOnlyViolations() {
        UUID dedicatedSaleItem = insertSaleItemFixture(orgA, "SALEKAB-APPENDONLY");
        UUID dedicatedRow = insertPhysicalRow(dedicatedSaleItem, lotA, "10.000");
        UUID dedicatedAllocation = insertKunyeAllocation(orgA, accountA, kunyeA, dedicatedSaleItem, "10.000");
        UUID id = UUID.randomUUID();
        insertBinding(id, orgA, accountA, dedicatedAllocation, dedicatedRow, "4.000");

        assertThatThrownBy(() -> jdbc.update("update " + SCHEMA + ".hks_kunye_allocation_lot_bindings "
                        + "set bound_quantity=5.000 where id=?", id))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("delete from " + SCHEMA + ".hks_kunye_allocation_lot_bindings where id=?", id))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(count("select count(*) from " + SCHEMA + ".hks_kunye_allocation_lot_bindings where id=? and bound_quantity=4.000", id))
                .isEqualTo(1);
    }

    @Test void validRowRoundTrips() {
        UUID dedicatedSaleItem = insertSaleItemFixture(orgA, "SALEKAB-VALID");
        UUID dedicatedRow = insertPhysicalRow(dedicatedSaleItem, lotA, "10.000");
        UUID dedicatedAllocation = insertKunyeAllocation(orgA, accountA, kunyeA, dedicatedSaleItem, "7.500");
        UUID id = UUID.randomUUID();
        insertBinding(id, orgA, accountA, dedicatedAllocation, dedicatedRow, "7.500");
        assertThat(count("select count(*) from " + SCHEMA + ".hks_kunye_allocation_lot_bindings where id=? and bound_quantity=7.500", id))
                .isEqualTo(1);
    }

    @AfterAll void cleanDisposableSchema() {
        if (!SCHEMA.matches("hks_kab_constraints_[a-f0-9]{32}")) throw new IllegalStateException("Unsafe test schema");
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

    private UUID insertLot(UUID organizationId, String lotNumber) {
        UUID companyId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        UUID adjustmentId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        jdbc.update("insert into " + SCHEMA + ".companies(id,organization_id,name,active,created_at,updated_at) "
                + "values(?,?,?,true,now(),now())", companyId, organizationId, "Company " + lotNumber);
        jdbc.update("insert into " + SCHEMA + ".branches(id,company_id,name,code,city,active,created_at,updated_at) "
                + "values(?,?,?,?,?,true,now(),now())", branchId, companyId, "Branch " + lotNumber, "BR-" + lotNumber, "Test City");
        jdbc.update("insert into " + SCHEMA + ".products(id,organization_id,code,name,default_unit,active,search_text,created_at,updated_at) "
                + "values(?,?,?,?,?,true,?,now(),now())", productId, organizationId, "PRD-" + lotNumber, "Product " + lotNumber, "KG", "PRODUCT " + lotNumber);
        jdbc.update("insert into " + SCHEMA + ".app_users(id,organization_id,username,password_hash,first_name,last_name,active,security_version,created_at,updated_at) "
                + "values(?,?,?,?,?,?,true,0,now(),now())", actorId, organizationId, "kab-lot-fixture-" + lotNumber, "x", "Lot", "Fixture");
        UUID lotId = UUID.randomUUID();
        // stock_adjustments and lots are governed by the V30 business-number trigger, whose body
        // resolves "business_number_sequences"/"organizations" unqualified against the calling
        // session's search_path - see HksLotAssociationConstraintPostgresTests.insertLot for the
        // full explanation. Point search_path at this test's isolated schema for this insert.
        new TransactionTemplate(transactionManager).execute(status -> {
            jdbc.execute("SET LOCAL search_path TO " + SCHEMA);
            jdbc.update("insert into stock_adjustments(id,organization_id,company_id,branch_id,product_id,"
                    + "adjustment_type,quantity,unit,reason,status,created_by_user_id,created_at) "
                    + "values(?,?,?,?,?,'ADJUSTMENT_IN',100.000,'KG','Kab test fixture','ACTIVE',?,now())",
                    adjustmentId, organizationId, companyId, branchId, productId, actorId);
            jdbc.update("insert into lots(id,organization_id,company_id,branch_id,product_id,"
                    + "origin_type,acquisition_type,stock_adjustment_id,lot_number,received_quantity,unit,received_at,active) "
                    + "values(?,?,?,?,?,'STOCK_ADJUSTMENT','PURCHASE',?,?,100.000,'KG',now(),true)",
                    lotId, organizationId, companyId, branchId, productId, adjustmentId, lotNumber);
            return null;
        });
        return lotId;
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
        // customers and sales are governed by the same V30 business-number trigger as lots above.
        new TransactionTemplate(transactionManager).execute(status -> {
            jdbc.execute("SET LOCAL search_path TO " + SCHEMA);
            jdbc.update("insert into customers(id,organization_id,customer_type,name,active,created_at,updated_at) "
                    + "values(?,?,'COMPANY',?,true,now(),now())", customerId, organizationId, "Customer " + label);
            jdbc.update("insert into sales(id,organization_id,company_id,branch_id,customer_id,sale_date,status,"
                    + "subtotal,total_amount,created_at,updated_at) "
                    + "values(?,?,?,?,?,current_date,'COMPLETED',100.00,100.00,now(),now())",
                    saleId, organizationId, companyId, branchId, customerId);
            jdbc.update("insert into sale_items(id,sale_id,product_id,quantity,unit,unit_price,line_total) "
                    + "values(?,?,?,10.000,'KG',10.0000,100.00)", saleItemId, saleId, productId);
            return null;
        });
        return saleItemId;
    }

    private UUID insertPhysicalRow(UUID saleItemId, UUID lotId, String quantity) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into " + SCHEMA + ".sale_item_lot_allocations(id,sale_item_id,lot_id,quantity,created_at) "
                + "values(?,?,?,?,now())", id, saleItemId, lotId, new BigDecimal(quantity));
        return id;
    }

    private UUID insertKunyeAllocation(UUID organizationId, UUID accountId, UUID kunyeId, UUID saleItemId, String quantity) {
        UUID id = UUID.randomUUID();
        executeAsIsolatedSchema(() -> jdbc.update("insert into hks_kunye_allocations("
                        + "id,organization_id,account_id,sale_item_id,kunye_id,allocated_quantity,allocated_unit,status,"
                        + "confirmed_at,created_by_user_id,created_at,updated_at) "
                        + "values(?,?,?,?,?,?,'KG','CONFIRMED',now(),?,now(),now())",
                id, organizationId, accountId, saleItemId, kunyeId, new BigDecimal(quantity), userA));
        return id;
    }

    private void insertBinding(UUID id, UUID organizationId, UUID accountId, UUID kunyeAllocationId,
            UUID saleItemLotAllocationId, String boundQuantity) {
        executeAsIsolatedSchema(() -> jdbc.update("insert into hks_kunye_allocation_lot_bindings("
                        + "id,organization_id,account_id,kunye_allocation_id,sale_item_lot_allocation_id,bound_quantity,created_at) "
                        + "values(?,?,?,?,?,?,now())",
                id, organizationId, accountId, kunyeAllocationId, saleItemLotAllocationId, new BigDecimal(boundQuantity)));
    }

    /**
     * Runs {@code work} with search_path pointed at this test's isolated schema for the duration
     * of one transaction, so that enforce_hks_kab_scope()'s (and enforce_hks_kunye_allocation_scope()'s)
     * unqualified lookups resolve here instead of against "public" (the pooled connection's default
     * search_path - see {@link #isolated}).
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
