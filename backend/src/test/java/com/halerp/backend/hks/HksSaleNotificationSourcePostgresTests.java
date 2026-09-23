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
 * Exercises the V48 SALE_KUNYE_ALLOCATION HksNotification source directly over JDBC, against an
 * isolated schema migrated to the latest version (never against {@code public}): the widened
 * {@code ck_hks_notification_source} CHECK, the extended {@code enforce_hks_notification_scope()}
 * tenant/branch lookup for this new source type, the additive
 * {@code enforce_hks_sale_notification_confirmed_evidence()} BEFORE INSERT guard requiring a
 * CONFIRMED allocation whose FULL allocated quantity is backed by immutable physical bindings (not
 * merely one existing row), and the {@code uk_hks_notification_sale_active} partial unique index
 * guaranteeing at most one live notification per allocation - and, once that notification reaches
 * CONFIRMED, no further original notification for that same allocation ever again (only
 * CANCELLED_BEFORE_SEND, an original command that was never actually sent, frees the slot).
 *
 * <p>Every insert here that touches hks_kunye_allocations/hks_kunye_allocation_lot_bindings/
 * hks_notifications fires triggers whose bodies resolve unqualified table names (sale_items,
 * sales, sale_item_lot_allocations, hks_kunye_allocations, branches, companies, app_users) against
 * the calling session's search_path - the same V30/V46/V47 pattern documented in
 * {@code HksKunyeAllocationConstraintPostgresTests} and
 * {@code HksKunyeAllocationLotBindingConstraintPostgresTests} - so every insert runs with
 * search_path pinned to this test's isolated schema via {@link #executeAsIsolatedSchema}.</p>
 */
@SpringBootTest
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class HksSaleNotificationSourcePostgresTests {
    private static final String SCHEMA = "hks_sale_notif_constraints_" + UUID.randomUUID().toString().replace("-", "");
    @Autowired DataSource dataSource;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactionManager;

    private UUID orgA;
    private UUID orgB;
    private UUID accountA;
    private UUID userA;
    private UUID kunyeA;
    private UUID lotA;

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
        insertOrganization(orgA, "Sale Notif Org A", "SALENOTIFORGA");
        insertOrganization(orgB, "Sale Notif Org B", "SALENOTIFORGB");
        accountA = UUID.randomUUID();
        insertHksAccount(accountA, orgA);
        userA = UUID.randomUUID();
        jdbc.update("insert into " + SCHEMA + ".app_users(id,organization_id,username,password_hash,first_name,last_name,active,security_version,created_at,updated_at) "
                + "values(?,?,?,?,?,?,true,0,now(),now())", userA, orgA, "sale-notif-test-user", "x", "Notif", "Tester");
        kunyeA = insertKunye(orgA, accountA, "K-NOTIF-A");
        lotA = insertLot(orgA, "LOTNOTIF-A");
    }

    @Test void rejectsSaleNotificationWhenAllocationIsNotConfirmed() {
        UUID saleItem = insertSaleItemFixture(orgA, "SALENOTIF-A1");
        insertPhysicalRow(saleItem, lotA, "10.000");
        UUID allocation = insertKunyeAllocation(orgA, accountA, kunyeA, saleItem, "10.000", "RESERVED");
        UUID branchId = branchIdForSaleItem(saleItem);
        UUID id = UUID.randomUUID();

        assertThatThrownBy(() -> insertNotification(id, orgA, accountA, branchId, allocation, userA))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(count("select count(*) from " + SCHEMA + ".hks_notifications where id=?", id)).isZero();
    }

    @Test void rejectsSaleNotificationWhenConfirmedAllocationHasNoPhysicalBinding() {
        UUID saleItem = insertSaleItemFixture(orgA, "SALENOTIF-A2");
        insertPhysicalRow(saleItem, lotA, "10.000");
        UUID allocation = insertKunyeAllocation(orgA, accountA, kunyeA, saleItem, "10.000", "CONFIRMED");
        UUID branchId = branchIdForSaleItem(saleItem);
        UUID id = UUID.randomUUID();

        assertThatThrownBy(() -> insertNotification(id, orgA, accountA, branchId, allocation, userA))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(count("select count(*) from " + SCHEMA + ".hks_notifications where id=?", id)).isZero();
    }

    @Test void rejectsSaleNotificationWhenConfirmedAllocationHasOnlyPartialPhysicalBinding() {
        // Verifies the FULL recorded quantity, not merely that some binding row exists: a 10kg
        // allocation with only 4kg of recorded evidence must still be rejected.
        UUID saleItem = insertSaleItemFixture(orgA, "SALENOTIF-A2B");
        UUID physicalRow = insertPhysicalRow(saleItem, lotA, "10.000");
        UUID allocation = insertKunyeAllocation(orgA, accountA, kunyeA, saleItem, "10.000", "CONFIRMED");
        insertBinding(orgA, accountA, allocation, physicalRow, "4.000");
        UUID branchId = branchIdForSaleItem(saleItem);
        UUID id = UUID.randomUUID();

        assertThatThrownBy(() -> insertNotification(id, orgA, accountA, branchId, allocation, userA))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(count("select count(*) from " + SCHEMA + ".hks_notifications where id=?", id)).isZero();
    }

    @Test void rejectsSaleNotificationWhoseAllocationBelongsToAnotherOrganization() {
        UUID foreignAccount = UUID.randomUUID();
        insertHksAccount(foreignAccount, orgB);
        UUID foreignKunye = insertKunye(orgB, foreignAccount, "K-NOTIF-B");
        UUID foreignLot = insertLot(orgB, "LOTNOTIF-B");
        UUID foreignSaleItem = insertSaleItemFixture(orgB, "SALENOTIF-B1");
        UUID foreignPhysicalRow = insertPhysicalRow(foreignSaleItem, foreignLot, "10.000");
        UUID foreignAllocation = insertKunyeAllocation(orgB, foreignAccount, foreignKunye, foreignSaleItem, "10.000", "CONFIRMED");
        insertBinding(orgB, foreignAccount, foreignAllocation, foreignPhysicalRow, "10.000");
        UUID branchId = branchIdForSaleItem(foreignSaleItem);
        UUID id = UUID.randomUUID();

        // organization_id=orgA declared, but the allocation/branch actually belong to orgB.
        assertThatThrownBy(() -> insertNotification(id, orgA, accountA, branchId, foreignAllocation, userA))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(count("select count(*) from " + SCHEMA + ".hks_notifications where id=?", id)).isZero();
    }

    @Test void rejectsBogusSourceTypeValue() {
        UUID saleItem = insertSaleItemFixture(orgA, "SALENOTIF-A3");
        UUID branchId = branchIdForSaleItem(saleItem);
        UUID id = UUID.randomUUID();
        UUID fakeSourceId = UUID.randomUUID();

        assertThatThrownBy(() -> executeAsIsolatedSchema(() -> jdbc.update("insert into hks_notifications("
                        + "id,organization_id,account_id,branch_id,source_type,source_id,command_version,"
                        + "business_command_key,payload_hash,mapping_snapshot_hash,payload_schema_version,"
                        + "payload_ciphertext,payload_nonce,payload_format_version,payload_key_version,"
                        + "status,created_by_user_id,created_at,updated_at) "
                        + "values(?,?,?,?,'NOT_A_REAL_SOURCE_TYPE',?,1,?,?,?,1,?,?,1,1,'DRAFT',?,now(),now())",
                id, orgA, accountA, branchId, fakeSourceId, hex64("k"), hex64("p"), hex64("m"),
                new byte[20], new byte[12], userA)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test void acceptsValidSaleNotificationForAConfirmedAllocationWithBindingEvidence() {
        UUID saleItem = insertSaleItemFixture(orgA, "SALENOTIF-A4");
        UUID physicalRow = insertPhysicalRow(saleItem, lotA, "10.000");
        UUID allocation = insertKunyeAllocation(orgA, accountA, kunyeA, saleItem, "10.000", "CONFIRMED");
        insertBinding(orgA, accountA, allocation, physicalRow, "10.000");
        UUID branchId = branchIdForSaleItem(saleItem);
        UUID id = UUID.randomUUID();

        insertNotification(id, orgA, accountA, branchId, allocation, userA);

        assertThat(count("select count(*) from " + SCHEMA + ".hks_notifications where id=? and status='DRAFT' "
                + "and source_type='SALE_KUNYE_ALLOCATION' and source_id=?", id, allocation)).isEqualTo(1);
    }

    @Test void rejectsASecondActiveSaleNotificationForTheSameAllocationEvenWithADifferentCommandVersion() {
        // Durable idempotency (point 2): uk_hks_notification_source_version alone permits two
        // different command_version rows for the same (org, account, source_type, source_id) to
        // coexist. The new partial unique index must reject a second non-terminal notification for
        // the very same allocation, even though its command_version differs.
        UUID saleItem = insertSaleItemFixture(orgA, "SALENOTIF-A5");
        UUID physicalRow = insertPhysicalRow(saleItem, lotA, "10.000");
        UUID allocation = insertKunyeAllocation(orgA, accountA, kunyeA, saleItem, "10.000", "CONFIRMED");
        insertBinding(orgA, accountA, allocation, physicalRow, "10.000");
        UUID branchId = branchIdForSaleItem(saleItem);
        UUID first = UUID.randomUUID();
        insertNotification(first, orgA, accountA, branchId, allocation, userA, 1);

        UUID second = UUID.randomUUID();
        assertThatThrownBy(() -> insertNotification(second, orgA, accountA, branchId, allocation, userA, 2))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(count("select count(*) from " + SCHEMA + ".hks_notifications where id=?", second)).isZero();
        assertThat(count("select count(*) from " + SCHEMA + ".hks_notifications where source_id=?", allocation)).isEqualTo(1);
    }

    @Test void allowsANewSaleNotificationOnceThePriorOneReachedATrueDeadEndState() {
        // Companion: once the first notification for an allocation reaches a genuine dead-end
        // state (CANCELLED_BEFORE_SEND), the partial unique index must free up for a legitimate
        // new command_version - proving the index targets "currently live", not "ever existed".
        UUID saleItem = insertSaleItemFixture(orgA, "SALENOTIF-A6");
        UUID physicalRow = insertPhysicalRow(saleItem, lotA, "10.000");
        UUID allocation = insertKunyeAllocation(orgA, accountA, kunyeA, saleItem, "10.000", "CONFIRMED");
        insertBinding(orgA, accountA, allocation, physicalRow, "10.000");
        UUID branchId = branchIdForSaleItem(saleItem);
        UUID first = UUID.randomUUID();
        insertNotification(first, orgA, accountA, branchId, allocation, userA, 1);
        executeAsIsolatedSchema(() -> jdbc.update("update hks_notifications set status='CANCELLED_BEFORE_SEND',"
                + "cancelled_by_user_id=?,cancelled_at=now() where id=?", userA, first));

        UUID second = UUID.randomUUID();
        insertNotification(second, orgA, accountA, branchId, allocation, userA, 2);

        assertThat(count("select count(*) from " + SCHEMA + ".hks_notifications where source_id=?", allocation)).isEqualTo(2);
    }

    @Test void rejectsAnotherOriginalSaleNotificationAfterTheFirstOneReachedConfirmed() {
        // Issue 1 fix: CONFIRMED means HKS already successfully accepted this exact original sales
        // notification. Unlike CANCELLED_BEFORE_SEND (a command that was never actually sent),
        // CONFIRMED must NOT free the slot - allowing a second, different command_version
        // notification for the same allocation after a successful submission would silently
        // duplicate an already-accepted regulatory declaration, and this phase implements no
        // verified correction/resubmission contract that could justify it.
        UUID saleItem = insertSaleItemFixture(orgA, "SALENOTIF-A7");
        UUID physicalRow = insertPhysicalRow(saleItem, lotA, "10.000");
        UUID allocation = insertKunyeAllocation(orgA, accountA, kunyeA, saleItem, "10.000", "CONFIRMED");
        insertBinding(orgA, accountA, allocation, physicalRow, "10.000");
        UUID branchId = branchIdForSaleItem(saleItem);
        UUID first = UUID.randomUUID();
        insertNotification(first, orgA, accountA, branchId, allocation, userA, 1);
        markNotificationConfirmed(first, userA);

        UUID second = UUID.randomUUID();
        assertThatThrownBy(() -> insertNotification(second, orgA, accountA, branchId, allocation, userA, 2))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(count("select count(*) from " + SCHEMA + ".hks_notifications where id=?", second)).isZero();
        assertThat(count("select count(*) from " + SCHEMA + ".hks_notifications where source_id=?", allocation)).isEqualTo(1);
    }

    @AfterAll void cleanDisposableSchema() {
        if (!SCHEMA.matches("hks_sale_notif_constraints_[a-f0-9]{32}")) throw new IllegalStateException("Unsafe test schema");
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
                + "values(?,?,?,?,?,?,true,0,now(),now())", actorId, organizationId, "sale-notif-lot-fixture-" + lotNumber, "x", "Lot", "Fixture");
        UUID lotId = UUID.randomUUID();
        new TransactionTemplate(transactionManager).execute(status -> {
            jdbc.execute("SET LOCAL search_path TO " + SCHEMA);
            jdbc.update("insert into stock_adjustments(id,organization_id,company_id,branch_id,product_id,"
                    + "adjustment_type,quantity,unit,reason,status,created_by_user_id,created_at) "
                    + "values(?,?,?,?,?,'ADJUSTMENT_IN',100.000,'KG','Sale notif test fixture','ACTIVE',?,now())",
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

    private UUID branchIdForSaleItem(UUID saleItemId) {
        return jdbc.queryForObject("select s.branch_id from " + SCHEMA + ".sale_items si "
                + "join " + SCHEMA + ".sales s on s.id = si.sale_id where si.id=?", UUID.class, saleItemId);
    }

    private UUID insertPhysicalRow(UUID saleItemId, UUID lotId, String quantity) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into " + SCHEMA + ".sale_item_lot_allocations(id,sale_item_id,lot_id,quantity,created_at) "
                + "values(?,?,?,?,now())", id, saleItemId, lotId, new BigDecimal(quantity));
        return id;
    }

    private UUID insertKunyeAllocation(UUID organizationId, UUID accountId, UUID kunyeId, UUID saleItemId,
            String quantity, String status) {
        UUID id = UUID.randomUUID();
        boolean confirmedLike = "CONFIRMED".equals(status);
        executeAsIsolatedSchema(() -> {
            if (confirmedLike) {
                jdbc.update("insert into hks_kunye_allocations("
                                + "id,organization_id,account_id,sale_item_id,kunye_id,allocated_quantity,allocated_unit,status,"
                                + "confirmed_at,created_by_user_id,created_at,updated_at) "
                                + "values(?,?,?,?,?,?,'KG','CONFIRMED',now(),?,now(),now())",
                        id, organizationId, accountId, saleItemId, kunyeId, new BigDecimal(quantity), userA);
            } else {
                jdbc.update("insert into hks_kunye_allocations("
                                + "id,organization_id,account_id,sale_item_id,kunye_id,allocated_quantity,allocated_unit,status,"
                                + "created_by_user_id,created_at,updated_at) "
                                + "values(?,?,?,?,?,?,'KG','RESERVED',?,now(),now())",
                        id, organizationId, accountId, saleItemId, kunyeId, new BigDecimal(quantity), userA);
            }
        });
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

    private void insertNotification(UUID id, UUID organizationId, UUID accountId, UUID branchId,
            UUID sourceAllocationId, UUID actorId) {
        insertNotification(id, organizationId, accountId, branchId, sourceAllocationId, actorId, 1);
    }

    private void insertNotification(UUID id, UUID organizationId, UUID accountId, UUID branchId,
            UUID sourceAllocationId, UUID actorId, int commandVersion) {
        executeAsIsolatedSchema(() -> jdbc.update("insert into hks_notifications("
                        + "id,organization_id,account_id,branch_id,source_type,source_id,command_version,"
                        + "business_command_key,payload_hash,mapping_snapshot_hash,payload_schema_version,"
                        + "payload_ciphertext,payload_nonce,payload_format_version,payload_key_version,"
                        + "status,created_by_user_id,created_at,updated_at) "
                        + "values(?,?,?,?,'SALE_KUNYE_ALLOCATION',?,?,?,?,?,1,?,?,1,1,'DRAFT',?,now(),now())",
                id, organizationId, accountId, branchId, sourceAllocationId, commandVersion,
                hex64(id.toString()), hex64(sourceAllocationId.toString()), hex64("m" + id),
                new byte[20], new byte[12], actorId));
    }

    /**
     * Advances a DRAFT notification (as produced by {@link #insertNotification}) all the way to a
     * genuinely valid CONFIRMED row, mirroring the real DRAFT -&gt; READY (approved) -&gt; SENDING
     * (claimed, {@code hks_submission_attempts} row created) -&gt; CONFIRMED (attempt completed)
     * lifecycle - not just whatever minimal column set happens to satisfy
     * {@code ck_hks_notification_approval} in isolation. Postgres validates CHECK constraints
     * against the row's final state after each statement, so this can set every required column in
     * one UPDATE rather than replaying each intermediate status transition, but every column a real
     * approval + completed submission attempt would have left behind is populated - exactly the
     * {@code insert into hks_notifications(...values(...,'READY',0,now(),?,?,now(),now(),now(),0)}
     * shape already established in {@code PreHksRemediationPostgresTests
     * .phaseFourClaimQuerySkipsLockedCommandAndRetainsTenantScope}, carried through to completion.
     */
    private void markNotificationConfirmed(UUID notificationId, UUID actorId) {
        UUID claimToken = UUID.randomUUID();
        String responseHash = hex64("resp" + notificationId);
        executeAsIsolatedSchema(() -> {
            jdbc.update("update hks_notifications set status='CONFIRMED',approved_by_user_id=?,approved_at=now(),"
                    + "attempt_count=1,confirmed_at=now(),returned_unique_id='ext-1',response_hash=? where id=?",
                    actorId, responseHash, notificationId);
            jdbc.update("insert into hks_submission_attempts(id,organization_id,notification_id,attempt_number,"
                    + "claim_token,worker_id,claimed_at,lease_until,dispatch_started_at,completed_at,"
                    + "delivery_certainty,transport_outcome,response_hash,retry_decision) "
                    + "select ?,organization_id,?,1,?,'test-worker',now(),now()+interval '5 minutes',now(),now(),"
                    + "'RESPONSE_RECEIVED','CONFIRMED',?,'NO_AUTO_RETRY' from hks_notifications where id=?",
                    UUID.randomUUID(), notificationId, claimToken, responseHash, notificationId);
        });
    }

    /** A syntactically valid 64-hex-char stand-in hash; content never needs to be a real SHA-256 digest for these tests. */
    private static String hex64(String seed) {
        String base = Integer.toHexString(Math.abs(seed.hashCode()));
        StringBuilder builder = new StringBuilder();
        while (builder.length() < 64) builder.append(base);
        return builder.substring(0, 64);
    }

    /**
     * Runs {@code work} with search_path pointed at this test's isolated schema for the duration
     * of one transaction, so unqualified lookups inside trigger function bodies (V30/V46/V47/V48)
     * resolve against this schema instead of "public" (the pooled connection's default - see
     * {@link #isolated}).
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
