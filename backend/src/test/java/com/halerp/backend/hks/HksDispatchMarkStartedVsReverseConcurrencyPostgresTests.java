package com.halerp.backend.hks;

import com.halerp.backend.hks.api.dto.ReverseHksKunyeAllocationRequest;
import com.halerp.backend.hks.application.HksDispatchTransactions;
import com.halerp.backend.hks.application.HksKunyeAllocationService;
import com.halerp.backend.hks.domain.HksKunyeAllocationStatus;
import com.halerp.backend.hks.domain.HksNotificationStatus;
import com.halerp.backend.hks.integration.soap.HksWriteProperties;
import com.halerp.backend.shared.security.AuthenticatedUserPrincipal;
import com.halerp.backend.user.domain.UserRole;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.*;

/**
 * A genuine two-transaction PostgreSQL race between {@code HksDispatchTransactions
 * .markDispatchStarted()} - the last transactional boundary before the actual, un-transacted HKS
 * network call - and {@code HksKunyeAllocationService.reverse()}, both real services against real
 * pessimistic locks (not mocks). Confirms the fix for the Phase 5D safety review's second finding:
 * {@code saleSourceNoLongerEligible()} previously only ran in {@code prepare()}, leaving a window
 * where an allocation could be reversed after {@code prepare()} committed but before
 * {@code markDispatchStarted()} ran, with nothing to catch it there.
 *
 * <p>{@code saleSourceNoLongerEligible()} now reads the {@code HksKunyeAllocation} via {@code
 * findForUpdate} - the exact same PESSIMISTIC_WRITE lock {@code reverse()} itself takes - so
 * whichever transaction is granted the row lock first is fully serialized ahead of the other. Both
 * possible orderings below are safe: if {@code markDispatchStarted()} wins, it correctly observes
 * the still-CONFIRMED allocation and proceeds (leaving the notification SENDING, primed for the
 * network call the worker makes next); if {@code reverse()} wins, {@code markDispatchStarted()}'s
 * subsequent (re-locked) read observes the now-committed REVERSED status and routes the
 * notification to REQUIRES_REVIEW instead of ever reaching the network call. In both orderings the
 * allocation itself always ends REVERSED, since {@code reverse()} has no dependency on notification
 * state at all.</p>
 */
@SpringBootTest
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class HksDispatchMarkStartedVsReverseConcurrencyPostgresTests {
    private static final String SCHEMA = "hks_dispatch_race_" + UUID.randomUUID().toString().replace("-", "");

    @Autowired DataSource dataSource;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate transactions;
    @Autowired HksDispatchTransactions dispatch;
    @Autowired HksKunyeAllocationService kunyeAllocations;
    @Autowired HksWriteProperties writeProperties;

    private UUID orgA;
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
        insertOrganization(orgA, "Dispatch Race Org", "DISPATCHRACEORG");
        accountA = UUID.randomUUID();
        insertHksAccount(accountA, orgA);
        userA = UUID.randomUUID();
        jdbc.update("insert into " + SCHEMA + ".app_users(id,organization_id,username,password_hash,first_name,last_name,active,security_version,created_at,updated_at) "
                + "values(?,?,?,?,?,?,true,0,now(),now())", userA, orgA, "dispatch-race-user", "x", "Race", "Tester");
        kunyeA = insertKunye(orgA, accountA, "K-DISPATCH-RACE");
        lotA = insertLot(orgA, "LOTDISPATCHRACE");
    }

    @AfterEach void resetWriteSwitches() {
        writeProperties.setDispatchEnabled(false);
        writeProperties.setSaleDispatchEnabled(false);
        SecurityContextHolder.clearContext();
    }

    @Test void markDispatchStartedAndReverseOfTheSameAllocationRaceToOneOfTwoSafeOutcomes() throws Exception {
        UUID saleId = UUID.randomUUID();
        UUID saleItem = insertSaleItemFixtureDraft(orgA, "DISPATCHRACE-A", saleId);
        UUID physicalRow = insertPhysicalRow(saleItem, lotA, "10.000");
        UUID allocation = insertKunyeAllocation(orgA, accountA, kunyeA, saleItem, "10.000");
        insertBinding(orgA, accountA, allocation, physicalRow, "10.000");
        UUID branchId = branchIdForSaleItem(saleItem);
        UUID notificationId = UUID.randomUUID();
        insertNotification(notificationId, orgA, accountA, branchId, allocation, userA);

        writeProperties.setDispatchEnabled(true);
        writeProperties.setSaleDispatchEnabled(true);
        HksDispatchTransactions.Claim claim = inSchema(() -> dispatch.claimEligible()).stream()
                .filter(candidate -> candidate.notificationId().equals(notificationId)).findFirst().orElseThrow();
        assertThat(inSchema(() -> jdbc.queryForObject("select status from hks_notifications where id=?", String.class, notificationId)))
                .isEqualTo(HksNotificationStatus.SENDING.name());

        // The sale is cancelled BEFORE the race starts (a precondition reverse() itself checks, not
        // part of the contended lock), isolating the race to exactly the shared HksKunyeAllocation
        // row lock between markDispatchStarted() and reverse().
        inSchemaVoid(() -> jdbc.update("update sales set status='CANCELLED' where id=?", saleId));

        Outcome markStartedOutcome = runConcurrently(
                () -> dispatch.markDispatchStarted(claim),
                () -> { authenticate(); return kunyeAllocations.reverse(allocation, new ReverseHksKunyeAllocationRequest("Race test reversal")); });

        String allocationStatus = inSchema(() -> jdbc.queryForObject(
                "select status from hks_kunye_allocations where id=?", String.class, allocation));
        String notificationStatus = inSchema(() -> jdbc.queryForObject(
                "select status from hks_notifications where id=?", String.class, notificationId));

        // reverse() has no dependency on notification/dispatch state at all, so it always succeeds
        // and the allocation always ends REVERSED regardless of ordering.
        assertThat(allocationStatus).isEqualTo(HksKunyeAllocationStatus.REVERSED.name());

        if (Boolean.TRUE.equals(markStartedOutcome.value())) {
            // markDispatchStarted() won the row lock race: it correctly observed the still-CONFIRMED
            // allocation and let dispatch proceed - the notification remains SENDING, primed for the
            // (never-actually-made, in this test) network call.
            assertThat(notificationStatus).isEqualTo(HksNotificationStatus.SENDING.name());
        } else {
            // reverse() won the row lock race and committed first: markDispatchStarted()'s subsequent
            // re-locked read correctly observed REVERSED and routed to review instead of proceeding.
            assertThat(notificationStatus).isEqualTo(HksNotificationStatus.REQUIRES_REVIEW.name());
            String lastErrorCategory = inSchema(() -> jdbc.queryForObject(
                    "select last_error_category from hks_notifications where id=?", String.class, notificationId));
            assertThat(lastErrorCategory).isEqualTo("SALE_SOURCE_NO_LONGER_ELIGIBLE");
        }
    }

    @AfterAll void cleanDisposableSchema() {
        if (!SCHEMA.matches("hks_dispatch_race_[a-f0-9]{32}")) throw new IllegalStateException("Unsafe test schema");
        jdbc.execute("DROP SCHEMA IF EXISTS " + SCHEMA + " CASCADE");
    }

    private void authenticate() {
        var principal = new AuthenticatedUserPrincipal(userA, orgA, "dispatch-race-user", Set.of(UserRole.ORG_ADMIN));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(principal, null,
                List.of(new SimpleGrantedAuthority("ROLE_ORG_ADMIN"))));
    }

    private Outcome runConcurrently(java.util.function.Supplier<Object> first, java.util.function.Supplier<Object> second) throws Exception {
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Object> left = executor.submit(() -> runInTransaction(ready, start, first));
            Future<Object> right = executor.submit(() -> runInTransaction(ready, start, second));
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            Object leftResult = left.get(20, TimeUnit.SECONDS);
            right.get(20, TimeUnit.SECONDS);
            return new Outcome(leftResult);
        } finally {
            start.countDown();
            executor.shutdownNow();
            assertThat(executor.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
        }
    }

    private Object runInTransaction(CountDownLatch ready, CountDownLatch start, java.util.function.Supplier<Object> work) {
        return transactions.execute(status -> {
            jdbc.execute("SET LOCAL search_path TO " + SCHEMA);
            ready.countDown();
            try {
                if (!start.await(10, TimeUnit.SECONDS)) throw new AssertionError("Concurrent start timed out");
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new AssertionError("Concurrent worker interrupted", exception);
            }
            return work.get();
        });
    }

    private record Outcome(Object value) {}

    private <T> T inSchema(java.util.function.Supplier<T> work) {
        return transactions.execute(status -> {
            jdbc.execute("SET LOCAL search_path TO " + SCHEMA);
            return work.get();
        });
    }

    private void inSchemaVoid(Runnable work) {
        transactions.executeWithoutResult(status -> {
            jdbc.execute("SET LOCAL search_path TO " + SCHEMA);
            work.run();
        });
    }

    private void insertOrganization(UUID id, String name, String code) {
        jdbc.update("insert into " + SCHEMA + ".organizations(id,name,code,active,created_at,updated_at) "
                + "values(?,?,?,true,now(),now())", id, name, code);
    }

    /**
     * Unlike the sibling constraint-test fixtures, this test's account must actually satisfy
     * {@code HksNotificationRepository.claimCandidates}'s real eligibility JOIN
     * ({@code a.enabled=true and a.account_mode='READ_WRITE'}) - account_mode defaults to
     * 'READ_ONLY' and enabled defaults to false (V40), so a notification against a
     * not-enabled/not-READ_WRITE account is never even a dispatch candidate, regardless of its own
     * status. Without this, {@code dispatch.claimEligible()} legitimately (and correctly) returns
     * an empty list.
     */
    private void insertHksAccount(UUID id, UUID organizationId) {
        jdbc.update("insert into " + SCHEMA + ".hks_accounts("
                + "id,organization_id,label,account_mode,enabled,credential_ciphertext,credential_nonce,"
                + "credential_format_version,credential_key_version,credentials_updated_at,created_at,updated_at) "
                + "values(?,?,?,'READ_WRITE',true,?,?,1,1,now(),now(),now())",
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
                + "values(?,?,?,?,?,?,true,0,now(),now())", actorId, organizationId, "dispatch-race-lot-fixture-" + lotNumber, "x", "Lot", "Fixture");
        UUID lotId = UUID.randomUUID();
        inSchemaVoid(() -> {
            jdbc.update("insert into stock_adjustments(id,organization_id,company_id,branch_id,product_id,"
                    + "adjustment_type,quantity,unit,reason,status,created_by_user_id,created_at) "
                    + "values(?,?,?,?,?,'ADJUSTMENT_IN',100.000,'KG','Dispatch race test fixture','ACTIVE',?,now())",
                    adjustmentId, organizationId, companyId, branchId, productId, actorId);
            jdbc.update("insert into lots(id,organization_id,company_id,branch_id,product_id,"
                    + "origin_type,acquisition_type,stock_adjustment_id,lot_number,received_quantity,unit,received_at,active) "
                    + "values(?,?,?,?,?,'STOCK_ADJUSTMENT','PURCHASE',?,?,100.000,'KG',now(),true)",
                    lotId, organizationId, companyId, branchId, productId, adjustmentId, lotNumber);
        });
        return lotId;
    }

    /** A DRAFT sale/sale item fixture - cancelled later via a raw status update, no stock/financial movements involved. */
    private UUID insertSaleItemFixtureDraft(UUID organizationId, String label, UUID saleId) {
        UUID companyId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        UUID saleItemId = UUID.randomUUID();
        jdbc.update("insert into " + SCHEMA + ".companies(id,organization_id,name,active,created_at,updated_at) "
                + "values(?,?,?,true,now(),now())", companyId, organizationId, "Company " + label);
        jdbc.update("insert into " + SCHEMA + ".branches(id,company_id,name,code,city,active,created_at,updated_at) "
                + "values(?,?,?,?,?,true,now(),now())", branchId, companyId, "Branch " + label, "BR-" + label, "Test City");
        jdbc.update("insert into " + SCHEMA + ".products(id,organization_id,code,name,default_unit,active,search_text,created_at,updated_at) "
                + "values(?,?,?,?,?,true,?,now(),now())", productId, organizationId, "PRD-" + label, "Product " + label, "KG", "PRODUCT " + label);
        inSchemaVoid(() -> {
            jdbc.update("insert into customers(id,organization_id,customer_type,name,active,created_at,updated_at) "
                    + "values(?,?,'COMPANY',?,true,now(),now())", customerId, organizationId, "Customer " + label);
            jdbc.update("insert into sales(id,organization_id,company_id,branch_id,customer_id,sale_date,status,"
                    + "subtotal,total_amount,created_at,updated_at) "
                    + "values(?,?,?,?,?,current_date,'DRAFT',100.00,100.00,now(),now())",
                    saleId, organizationId, companyId, branchId, customerId);
            jdbc.update("insert into sale_items(id,sale_id,product_id,quantity,unit,unit_price,line_total) "
                    + "values(?,?,?,10.000,'KG',10.0000,100.00)", saleItemId, saleId, productId);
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

    private UUID insertKunyeAllocation(UUID organizationId, UUID accountId, UUID kunyeId, UUID saleItemId, String quantity) {
        UUID id = UUID.randomUUID();
        inSchemaVoid(() -> jdbc.update("insert into hks_kunye_allocations("
                        + "id,organization_id,account_id,sale_item_id,kunye_id,allocated_quantity,allocated_unit,status,"
                        + "confirmed_at,created_by_user_id,created_at,updated_at) "
                        + "values(?,?,?,?,?,?,'KG','CONFIRMED',now(),?,now(),now())",
                id, organizationId, accountId, saleItemId, kunyeId, new BigDecimal(quantity), userA));
        return id;
    }

    private void insertBinding(UUID organizationId, UUID accountId, UUID kunyeAllocationId,
            UUID saleItemLotAllocationId, String boundQuantity) {
        UUID id = UUID.randomUUID();
        inSchemaVoid(() -> jdbc.update("insert into hks_kunye_allocation_lot_bindings("
                        + "id,organization_id,account_id,kunye_allocation_id,sale_item_lot_allocation_id,bound_quantity,created_at) "
                        + "values(?,?,?,?,?,?,now())",
                id, organizationId, accountId, kunyeAllocationId, saleItemLotAllocationId, new BigDecimal(boundQuantity)));
    }

    private void insertNotification(UUID id, UUID organizationId, UUID accountId, UUID branchId,
            UUID sourceAllocationId, UUID actorId) {
        inSchemaVoid(() -> jdbc.update("insert into hks_notifications("
                        + "id,organization_id,account_id,branch_id,source_type,source_id,command_version,"
                        + "business_command_key,payload_hash,mapping_snapshot_hash,payload_schema_version,"
                        + "payload_ciphertext,payload_nonce,payload_format_version,payload_key_version,"
                        + "status,next_attempt_at,approved_by_user_id,approved_at,created_by_user_id,created_at,updated_at) "
                        + "values(?,?,?,?,'SALE_KUNYE_ALLOCATION',?,1,?,?,?,1,?,?,1,1,'READY',now(),?,now(),?,now(),now())",
                id, organizationId, accountId, branchId, sourceAllocationId,
                hex64(id.toString()), hex64(sourceAllocationId.toString()), hex64("m" + id),
                new byte[20], new byte[12], actorId, actorId));
    }

    /** A syntactically valid 64-hex-char stand-in hash; content never needs to be a real SHA-256 digest for these tests. */
    private static String hex64(String seed) {
        String base = Integer.toHexString(Math.abs(seed.hashCode()));
        StringBuilder builder = new StringBuilder();
        while (builder.length() < 64) builder.append(base);
        return builder.substring(0, 64);
    }
}
