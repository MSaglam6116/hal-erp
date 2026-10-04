package com.halerp.backend.hardening;

import com.halerp.backend.consignment.api.dto.*;
import com.halerp.backend.consignment.application.ConsignmentReceiptService;
import com.halerp.backend.customer.api.dto.*;
import com.halerp.backend.customer.application.CustomerService;
import com.halerp.backend.customer.domain.CustomerType;
import com.halerp.backend.producer.api.dto.*;
import com.halerp.backend.producer.application.ProducerService;
import com.halerp.backend.producer.domain.ProducerType;
import com.halerp.backend.dashboard.application.DashboardQueryService;
import com.halerp.backend.financial.api.dto.*;
import com.halerp.backend.financial.application.FinancialTransactionService;
import com.halerp.backend.financial.domain.PaymentMethod;
import com.halerp.backend.hks.api.dto.*;
import com.halerp.backend.hks.application.*;
import com.halerp.backend.hks.domain.HksAccountMode;
import com.halerp.backend.hks.domain.HksNotificationStatus;
import com.halerp.backend.hks.integration.soap.HksWriteProperties;
import com.halerp.backend.hks.persistence.HksNotificationRepository;
import com.halerp.backend.inventory.api.dto.*;
import com.halerp.backend.inventory.application.StockAdjustmentService;
import com.halerp.backend.inventory.application.StockTransferService;
import com.halerp.backend.inventory.domain.StockAdjustmentType;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.receiving.api.dto.*;
import com.halerp.backend.receiving.application.GoodsReceiptService;
import com.halerp.backend.receiving.application.InvalidGoodsReceiptStateException;
import com.halerp.backend.sale.api.dto.*;
import com.halerp.backend.sale.application.*;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.shared.application.CreateSubmissionService;
import com.halerp.backend.shared.security.AuthenticatedUserPrincipal;
import com.halerp.backend.treasury.api.dto.*;
import com.halerp.backend.treasury.application.TreasuryAccountService;
import com.halerp.backend.treasury.application.TreasuryTransferService;
import com.halerp.backend.treasury.domain.TreasuryAccountType;
import com.halerp.backend.user.domain.UserRole;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import static org.assertj.core.api.Assertions.*;

/** Focused database regressions in a disposable schema; no acceptance data is used. */
@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PreHksRemediationPostgresTests {
    @Autowired DataSource source;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired CreateSubmissionService submissions;
    @Autowired CustomerService customers;
    @Autowired ProducerService producers;
    @Autowired FinancialTransactionService finance;
    @Autowired TreasuryAccountService treasury;
    @Autowired DashboardQueryService dashboard;
    @Autowired GoodsReceiptService receipts;
    @Autowired ConsignmentReceiptService consignments;
    @Autowired HksAccountService hksAccounts;
    @Autowired HksWorkplaceMappingService hksWorkplaces;
    @Autowired HksNotificationRepository hksNotifications;
    @Autowired HksDispatchTransactions hksDispatch;
    @Autowired HksWriteProperties hksWriteProperties;
    @Autowired SaleService sales;
    @Autowired StockAdjustmentService adjustments;
    @Autowired StockTransferService transfers;
    @Autowired TreasuryTransferService treasuryTransfers;
    @Autowired jakarta.persistence.EntityManager entityManager;
    @Autowired org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;
    private static final String schema = "remediation_test_" + UUID.randomUUID().toString().replace("-", "");
    /** Plaintext behind fixture()'s app_users row; used to exercise the READ_WRITE confirmation password check for real. */
    private static final String ACTOR_PASSWORD = "Fixture-Actor-Password-1!";

    @DynamicPropertySource static void isolatedSchema(DynamicPropertyRegistry properties) {
        // Flyway creates this schema before Hibernate validates it, including on a fresh database.
        properties.add("spring.flyway.enabled", () -> true);
        properties.add("spring.flyway.schemas", () -> schema);
        properties.add("spring.flyway.default-schema", () -> schema);
        // Do not leave a disposable session search_path on the external transaction pool.
        // JPA qualifies its tables; JDBC uses SET LOCAL inside transaction() below.
        properties.add("spring.datasource.hikari.connection-init-sql", () -> "SET search_path TO public");
        properties.add("spring.jpa.properties.hibernate.default_schema", () -> schema);
        // The context starts at V38 so the test can rehearse V39 through V43 against populated data.
        // Entity SQL is used only after the explicit upgrade in @BeforeAll.
        properties.add("spring.jpa.hibernate.ddl-auto", () -> "none");
        properties.add("spring.flyway.target", () -> "38");
        // Isolated test-only key. Production has no default and must supply its own versioned key.
        properties.add("halerp.hks.encryption.active-key-version", () -> "91");
        properties.add("halerp.hks.encryption.keys.91",
                () -> "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=");
    }
    @AfterAll void cleanup() {
        if (!schema.matches("remediation_test_[a-f0-9]{32}")) throw new IllegalStateException("Unsafe test schema");
        jdbc.execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
    }

    private Map<String, String> upgradeBefore;
    private Map<String, String> upgradeAfter;

    @BeforeAll void rehearsePopulatedV38Upgrade() {
        // Current entities need the additive V40 columns while constructing a representative
        // V38 fixture. These test-only shims are removed before Flyway sees the old schema.
        installV40CompatibilityColumnsForFixture();
        Fixture f = fixture();
        var customer = transaction(f, () -> customers.create(f.org, customer("V38 existing customer")));
        var producer = transaction(f, () -> producers.create(f.org, producer("V38 existing producer")));
        UUID product = product(f);
        transaction(f, () -> {
            var receipt = receipts.create(f.branch, receipt(producer.id(), product, "100"));
            receipts.complete(receipt.id());
            var sale = sales.create(f.branch, sale(customer.id(), product, "10"));
            sales.complete(sale.id());
            var cash = treasury.create(new CreateTreasuryAccountRequest("V38-CASH", "V38 cash", TreasuryAccountType.CASH, null));
            LocalDate today = LocalDate.now();
            treasury.opening(cash.id(), new TreasuryOpeningBalanceRequest(new BigDecimal("5000"), today, "V38 opening"));
            finance.createCollection(customer.id(), new CreateCustomerCollectionRequest(f.branch, cash.id(), new BigDecimal("400"), today, PaymentMethod.CASH, null, null));
            var collection = finance.createCollection(customer.id(), new CreateCustomerCollectionRequest(f.branch, cash.id(), BigDecimal.TEN, today, PaymentMethod.CASH, null, null));
            finance.cancelCollection(collection.id());
            finance.createPayment(producer.id(), new CreateProducerPaymentRequest(f.branch, cash.id(), new BigDecimal("1000"), today, PaymentMethod.CASH, null, null));
            var payment = finance.createPayment(producer.id(), new CreateProducerPaymentRequest(f.branch, cash.id(), BigDecimal.TEN, today, PaymentMethod.CASH, null, null));
            finance.cancelPayment(payment.id());
            var actor = new com.halerp.backend.platform.domain.PlatformUser("migration-actor", null, "unused-test-hash", "Migration", "Actor");
            entityManager.persist(actor); entityManager.flush();
            var now = java.time.Instant.now();
            var plan = new com.halerp.backend.platform.domain.PlatformProduct("V38-PLAN", "Existing plan", null, null, 1,
                    com.halerp.backend.subscription.domain.SubscriptionDurationUnit.MONTHS, 1, true, actor.getId(), now);
            entityManager.persist(plan); entityManager.flush();
            var price = new com.halerp.backend.platform.domain.PlatformProductPrice(plan.getId(), new BigDecimal("1000"), new BigDecimal("20"), "TRY", today, null, actor.getId(), now);
            entityManager.persist(price); entityManager.flush();
            entityManager.persist(new com.halerp.backend.subscription.domain.OrganizationSubscription(
                    entityManager.getReference(Organization.class, f.org), plan, price, now, now));
            entityManager.flush();
            return null;
        });
        upgradeBefore = snapshotBusinessTables();
        removeV40CompatibilityColumnsBeforeMigration();
        var flyway = Flyway.configure().dataSource(source).schemas(schema).defaultSchema(schema).target("43").load();
        assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("38");
        assertThat(flyway.migrate().migrationsExecuted).isEqualTo(5);
        // The real V54 migration is outside this test's target range; re-add the one column it
        // introduces so the "no business row changed" snapshot comparison stays apples-to-apples.
        jdbc.execute("alter table " + schema + ".products add column default_vat_rate numeric(5,2) not null default 20.00");
        upgradeAfter = snapshotBusinessTables();
        assertThat(upgradeAfter).isEqualTo(upgradeBefore);
        assertThat(jdbc.queryForObject("select count(*) from " + schema + ".create_submissions", Long.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from pg_constraint where conrelid=?::regclass and not convalidated", Long.class, schema + ".create_submissions")).isZero();
        assertThat(jdbc.queryForObject("select count(*) from pg_constraint where conrelid=?::regclass and contype='f'", Long.class, schema + ".create_submissions")).isEqualTo(2);
        assertThat(jdbc.queryForObject("select count(*) from pg_constraint where conrelid=?::regclass and contype='u'", Long.class, schema + ".create_submissions")).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from " + schema + ".consignment_receipts", Long.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from " + schema + ".hks_accounts", Long.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from " + schema + ".hks_workplace_mappings", Long.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from " + schema + ".hks_reference_entries", Long.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from " + schema + ".hks_reference_sync_states", Long.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from " + schema + ".hks_product_mappings", Long.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from " + schema + ".hks_incoming_observations", Long.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from " + schema + ".inbound_shipment_drafts", Long.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from " + schema + ".inbound_shipment_lines", Long.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from " + schema + ".inbound_shipment_sources", Long.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from " + schema + ".hks_notifications", Long.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from " + schema + ".hks_submission_attempts", Long.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from " + schema + ".hks_notification_status_history", Long.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from " + schema + ".hks_reconciliation_attempts", Long.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from " + schema + ".lots where acquisition_type <> 'PURCHASE'", Long.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from " + schema + ".branches where operating_mode_policy <> 'TRADER_ONLY' or default_business_mode <> 'TRADER'", Long.class)).isZero();
        flyway.validate();
        assertThat(flyway.migrate().migrationsExecuted).isZero();
        System.out.println("V43_UPGRADE: populated V38 -> V43 applied 5; historical business rows preserved; Phase 1/2/3/4 tables empty; lot/branch defaults verified; validate OK; repeat 0. Tables=" + upgradeBefore);
    }

    private void installV40CompatibilityColumnsForFixture() {
        jdbc.execute("alter table " + schema + ".branches add column operating_mode_policy varchar(30) not null default 'TRADER_ONLY'");
        jdbc.execute("alter table " + schema + ".branches add column default_business_mode varchar(30) not null default 'TRADER'");
        jdbc.execute("alter table " + schema + ".goods_receipts add column inbound_shipment_draft_id uuid");
        jdbc.execute("alter table " + schema + ".lots add column acquisition_type varchar(20) not null default 'PURCHASE'");
        jdbc.execute("alter table " + schema + ".lots add column consignment_receipt_id uuid");
        jdbc.execute("alter table " + schema + ".lots add column consignment_receipt_item_id uuid");
        // V54 added products.default_vat_rate. Mirror that one column in advance so the
        // current Product entity's INSERT/SELECT path still binds against this V38-pinned schema.
        jdbc.execute("alter table " + schema + ".products add column default_vat_rate numeric(5,2) not null default 20.00");
    }

    private void removeV40CompatibilityColumnsBeforeMigration() {
        jdbc.execute("alter table " + schema + ".lots drop column consignment_receipt_item_id");
        jdbc.execute("alter table " + schema + ".lots drop column consignment_receipt_id");
        jdbc.execute("alter table " + schema + ".lots drop column acquisition_type");
        jdbc.execute("alter table " + schema + ".branches drop column default_business_mode");
        jdbc.execute("alter table " + schema + ".branches drop column operating_mode_policy");
        jdbc.execute("alter table " + schema + ".goods_receipts drop column inbound_shipment_draft_id");
        jdbc.execute("alter table " + schema + ".products drop column default_vat_rate");
    }

    @Test void populatedV38UpgradeToV43PreservesEveryExistingBusinessRow() {
        assertThat(upgradeAfter).isEqualTo(upgradeBefore);
        for (String table : List.of("customers", "producers", "goods_receipts", "sales", "inventory_movements", "financial_movements", "organization_subscriptions"))
            assertThat(upgradeBefore.get(table)).as(table).doesNotStartWith("0:");
    }

    private Map<String, String> snapshotBusinessTables() {
        Map<String, String> result = new TreeMap<>();
        var tables = jdbc.queryForList("select table_name from information_schema.tables where table_schema=? and table_type='BASE TABLE' and table_name not in ('flyway_schema_history','create_submissions','consignment_receipts','consignment_receipt_items','hks_accounts','hks_workplace_mappings','hks_reference_entries','hks_reference_sync_states','hks_product_mappings','hks_incoming_observations','inbound_shipment_drafts','inbound_shipment_lines','inbound_shipment_sources','hks_notifications','hks_submission_attempts','hks_notification_status_history','hks_reconciliation_attempts') order by table_name", String.class, schema);
        for (String table : tables) {
            if (!table.matches("[a-z_]+")) throw new IllegalStateException("Unexpected test table");
            // Only count/hash output is materialized; no credentials or row payloads leave the database.
            String row = switch (table) {
                case "branches" -> "to_jsonb(t) - 'operating_mode_policy' - 'default_business_mode'";
                case "lots" -> "to_jsonb(t) - 'acquisition_type' - 'consignment_receipt_id' - 'consignment_receipt_item_id'";
                case "goods_receipts" -> "to_jsonb(t) - 'inbound_shipment_draft_id'";
                default -> "to_jsonb(t)";
            };
            String where = table.equals("business_number_types") ? " where number_type <> 'CONSIGNMENT_RECEIPT'" : "";
            result.put(table, jdbc.queryForObject("select count(*)::text || ':' || md5(coalesce(string_agg(("
                    + row + ")::text, '' order by (" + row + ")::text),'')) from " + schema + "." + table + " t" + where, String.class));
        }
        return result;
    }

    @Test void sameKeyRemainsIsolatedBetweenActorsAndChangedPayloadReturns409() {
        Fixture first = fixture();
        Fixture second = new Fixture(first.org, UUID.randomUUID(), first.branch);
        transaction(first, () -> { jdbc.update("insert into app_users(id,organization_id,username,password_hash,first_name,last_name,active,created_at,updated_at) values(?,?,'second-actor','unused','Second','Actor',true,now(),now())", second.actor, first.org); return null; });
        UUID key = UUID.randomUUID(); var request = customer("Actor scoped request");
        var a = transaction(first, () -> submissions.execute(key, "CUSTOMER", request, CustomerResponse.class, () -> customers.create(first.org, request)));
        var b = transaction(second, () -> submissions.execute(key, "CUSTOMER", request, CustomerResponse.class, () -> customers.create(second.org, request)));
        assertThat(a.id()).isNotEqualTo(b.id());
        var repeated = transaction(first, () -> submissions.execute(key, "CUSTOMER", request, CustomerResponse.class, () -> { throw new AssertionError("Replay executed"); }));
        assertThat(repeated.id()).isEqualTo(a.id());
        assertThatThrownBy(() -> transaction(first, () -> submissions.execute(key, "CUSTOMER", customer("Changed"), CustomerResponse.class, () -> customers.create(first.org, customer("Changed")))))
                .isInstanceOfSatisfying(org.springframework.web.server.ResponseStatusException.class, error -> assertThat(error.getStatusCode().value()).isEqualTo(409));
        transaction(first, () -> { assertCreateAudit(first, a.id(), "CUSTOMER", a.businessNumber(), "Actor scoped request"); assertCreateAudit(second, b.id(), "CUSTOMER", b.businessNumber(), "Actor scoped request"); return null; });
    }

    @Test void concurrentCustomerSubmissionCreatesOneCustomerNumberAndOneAudit() throws Exception {
        Fixture f = fixture(); UUID key = UUID.randomUUID();
        var request = customer("Concurrent customer");
        var entered = new CountDownLatch(1); var release = new CountDownLatch(1);
        var attempts = new AtomicInteger();
        Supplier<CustomerResponse> create = () -> {
            attempts.incrementAndGet(); entered.countDown();
            try { if (!release.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Test timeout"); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IllegalStateException(e); }
            return customers.create(f.org, request);
        };
        try (var workers = Executors.newFixedThreadPool(2)) {
            var first = workers.submit(() -> transaction(f, () -> submissions.execute(key, "CUSTOMER:" + f.org,
                    request, CustomerResponse.class, create)));
            assertThat(entered.await(10, TimeUnit.SECONDS)).isTrue();
            var secondStarted = new CountDownLatch(1);
            var second = workers.submit(() -> { secondStarted.countDown(); return transaction(f, () -> submissions.execute(key,
                    "CUSTOMER:" + f.org, request, CustomerResponse.class, create)); });
            assertThat(secondStarted.await(10, TimeUnit.SECONDS)).isTrue();
            release.countDown();
            var a = first.get(20, TimeUnit.SECONDS); var b = second.get(20, TimeUnit.SECONDS);
            assertThat(a.id()).isEqualTo(b.id()); assertThat(a.businessNumber()).isEqualTo("MUS-000001");
            assertThat(attempts).hasValue(1);
            transaction(f, () -> {
                assertThat(count("customers", f.org)).isEqualTo(1);
                assertCreateAudit(f, a.id(), "CUSTOMER", "MUS-000001", "Concurrent customer"); return null;
            });
        } finally { release.countDown(); }
    }

    @Test void rollbackRemovesCustomerProducerAndCreateAuditAndAllowsSameKeyRetry() {
        Fixture f = fixture(); UUID key = UUID.randomUUID();
        var request = customer("Rollback customer");
        assertThatThrownBy(() -> transaction(f, () -> submissions.execute(key, "CUSTOMER", request,
                CustomerResponse.class, () -> { customers.create(f.org, request); throw new IllegalStateException("forced rollback"); })))
                .hasMessage("forced rollback");
        assertThatThrownBy(() -> transaction(f, () -> {
            producers.create(f.org, producer("Rollback producer")); throw new IllegalStateException("forced rollback");
        })).hasMessage("forced rollback");
        transaction(f, () -> {
            for (String table : List.of("customers", "producers", "audit_events", "create_submissions"))
                assertThat(count(table, f.org)).as(table).isZero();
            var c = submissions.execute(key, "CUSTOMER", request, CustomerResponse.class, () -> customers.create(f.org, request));
            var p = producers.create(f.org, producer("Producer label"));
            assertCreateAudit(f, c.id(), "CUSTOMER", "MUS-000001", "Rollback customer");
            assertCreateAudit(f, p.id(), "PRODUCER", "URE-000001", "Producer label");
            return null;
        });
    }

    @Test void keyIsScopedAndCannotBeReusedForChangedInputButSeparateSubmissionsMayHaveSameName() {
        Fixture f = fixture(), other = fixture(); UUID key = UUID.randomUUID();
        var request = customer("Same name");
        var a = transaction(f, () -> submissions.execute(key, "CUSTOMER", request, CustomerResponse.class, () -> customers.create(f.org, request)));
        var b = transaction(other, () -> submissions.execute(key, "CUSTOMER", request, CustomerResponse.class, () -> customers.create(other.org, request)));
        assertThat(a.id()).isNotEqualTo(b.id());
        assertThatThrownBy(() -> transaction(f, () -> submissions.execute(key, "CUSTOMER", customer("Changed"),
                CustomerResponse.class, () -> customers.create(f.org, customer("Changed")))))
                .isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
        var legitimate = transaction(f, () -> submissions.execute(UUID.randomUUID(), "CUSTOMER", request,
                CustomerResponse.class, () -> customers.create(f.org, request)));
        assertThat(legitimate.id()).isNotEqualTo(a.id());
        assertThat(legitimate.businessNumber()).isEqualTo("MUS-000002");
    }

    @Test void dailyDashboardNetsActualCollectionAndPaymentCancellations() {
        Fixture f = fixture();
        transaction(f, () -> {
            var c = customers.create(f.org, customer("Customer"));
            var p = producers.create(f.org, producer("Producer"));
            var account = treasury.create(new CreateTreasuryAccountRequest("CASH", "Test cash", TreasuryAccountType.CASH, null));
            LocalDate today = LocalDate.now();
            treasury.opening(account.id(), new TreasuryOpeningBalanceRequest(new BigDecimal("5000"), today, "Test opening"));
            finance.createCollection(c.id(), new CreateCustomerCollectionRequest(f.branch, account.id(), new BigDecimal("400"), today, PaymentMethod.CASH, null, null));
            var cancelledCollection = finance.createCollection(c.id(), new CreateCustomerCollectionRequest(f.branch, account.id(), BigDecimal.TEN, today, PaymentMethod.CASH, null, null));
            finance.cancelCollection(cancelledCollection.id());
            finance.createPayment(p.id(), new CreateProducerPaymentRequest(f.branch, account.id(), new BigDecimal("1000"), today, PaymentMethod.CASH, null, null));
            var cancelledPayment = finance.createPayment(p.id(), new CreateProducerPaymentRequest(f.branch, account.id(), BigDecimal.TEN, today, PaymentMethod.CASH, null, null));
            finance.cancelPayment(cancelledPayment.id());
            var result = dashboard.getDashboard(f.branch);
            assertThat(result.today().customerCollections()).isEqualByComparingTo("400");
            assertThat(result.today().producerPayments()).isEqualByComparingTo("1000");
            return null;
        });
    }

    @Test void producerReplayKeepsOneCreateAuditAndOneBusinessNumber() {
        Fixture f = fixture(); var request = producer("Producer snapshot");
        var saved = replay(f, "PRODUCER:" + f.org, request, ProducerResponse.class,
                () -> producers.create(f.org, request));
        transaction(f, () -> {
            assertThat(count("producers", f.org)).isEqualTo(1);
            assertCreateAudit(f, saved.id(), "PRODUCER", "URE-000001", "Producer snapshot");
            return null;
        });
    }

    @Test void commercialCreateReplaysDoNotRepeatLedgerOrInventoryEffects() {
        Fixture f = fixture(); LocalDate today = LocalDate.now();
        var customer = transaction(f, () -> customers.create(f.org, customer("Customer")));
        var producer = transaction(f, () -> producers.create(f.org, producer("Producer")));
        UUID product = product(f);
        var receiptRequest = receipt(producer.id(), product, "100");
        var receipt = replay(f, "GOODS_RECEIPT:" + f.branch, receiptRequest, GoodsReceiptResponse.class,
                () -> receipts.create(f.branch, receiptRequest));
        transaction(f, () -> receipts.complete(receipt.id()));
        assertThatThrownBy(() -> transaction(f, () -> receipts.complete(receipt.id())))
                .isInstanceOf(InvalidGoodsReceiptStateException.class);

        var saleRequest = sale(customer.id(), product, "10");
        var sale = replay(f, "SALE:" + f.branch, saleRequest, SaleResponse.class,
                () -> sales.create(f.branch, saleRequest));
        transaction(f, () -> sales.complete(sale.id()));
        assertThatThrownBy(() -> transaction(f, () -> sales.complete(sale.id())))
                .isInstanceOf(InvalidSaleStateException.class);

        var adjustment = new CreateStockAdjustmentRequest(product, StockAdjustmentType.ADJUSTMENT_OUT,
                BigDecimal.ONE, UnitOfMeasure.KG, "Test correction", null);
        replay(f, "STOCK_ADJUSTMENT:" + f.branch, adjustment, StockAdjustmentResponse.class,
                () -> adjustments.create(f.branch, adjustment));
        UUID destination = transaction(f, () -> {
            UUID id = UUID.randomUUID();
            jdbc.update("insert into branches(id,company_id,name,code,city,active,created_at,updated_at) " +
                    "select ?,company_id,'Destination','DEST',city,true,now(),now() from branches where id=?", id, f.branch);
            return id;
        });
        var transfer = new StockTransferRequest(f.branch, destination, today, null,
                List.of(new StockTransferItemRequest(product, BigDecimal.ONE, UnitOfMeasure.KG, null)));
        var savedTransfer = replay(f, "STOCK_TRANSFER", transfer, StockTransferResponse.class, () -> transfers.create(transfer));
        transaction(f, () -> transfers.complete(savedTransfer.id()));
        assertThatThrownBy(() -> transaction(f, () -> transfers.complete(savedTransfer.id())))
                .isInstanceOf(com.halerp.backend.inventory.application.StockTransferConflictException.class);

        var cash = transaction(f, () -> treasury.create(new CreateTreasuryAccountRequest("CASH", "Cash", TreasuryAccountType.CASH, null)));
        var bank = transaction(f, () -> treasury.create(new CreateTreasuryAccountRequest("BANK", "Bank", TreasuryAccountType.BANK, null)));
        transaction(f, () -> treasury.opening(cash.id(), new TreasuryOpeningBalanceRequest(new BigDecimal("5000"), today, "Opening")));
        var collection = new CreateCustomerCollectionRequest(f.branch, cash.id(), new BigDecimal("400"), today, PaymentMethod.CASH, null, null);
        replay(f, "COLLECTION:" + customer.id(), collection, CustomerCollectionResponse.class,
                () -> finance.createCollection(customer.id(), collection));
        var payment = new CreateProducerPaymentRequest(f.branch, cash.id(), new BigDecimal("1000"), today, PaymentMethod.CASH, null, null);
        replay(f, "PAYMENT:" + producer.id(), payment, ProducerPaymentResponse.class,
                () -> finance.createPayment(producer.id(), payment));
        var treasuryTransfer = new CreateTreasuryTransferRequest(cash.id(), bank.id(), new BigDecimal("100"), today, null);
        replay(f, "TREASURY_TRANSFER", treasuryTransfer, TreasuryTransferResponse.class,
                () -> treasuryTransfers.create(treasuryTransfer));
        transaction(f, () -> {
            for (String table : List.of("goods_receipts", "sales", "stock_adjustments", "stock_transfers",
                    "customer_collections", "producer_payments", "treasury_transfers")) {
                assertThat(jdbc.queryForObject("select count(*) from " + table + " where organization_id=?", Long.class, f.org))
                        .as(table).isEqualTo(1);
            }
            assertThat(jdbc.queryForObject("select sum(quantity) from inventory_movements where organization_id=? and branch_id=?",
                    BigDecimal.class, f.org, f.branch)).isEqualByComparingTo("88");
            assertThat(jdbc.queryForObject("select count(*) from financial_movements where organization_id=?", Long.class, f.org)).isEqualTo(4);
            assertThat(jdbc.queryForObject("select count(*) from treasury_movements where organization_id=?", Long.class, f.org)).isEqualTo(5);
            assertThat(jdbc.queryForObject("select sum(amount) from treasury_movements where treasury_account_id=?", BigDecimal.class, cash.id()))
                    .isEqualByComparingTo("4300");
            return null;
        });
    }

    @Test void purchaseAndConsignmentCompletionHaveDistinctFinancialAndLotProvenance() {
        Fixture f = fixture();
        var producer = transaction(f, () -> producers.create(f.org, producer("Dual mode producer")));
        UUID product = product(f);
        transaction(f, () -> {
            jdbc.update("update branches set operating_mode_policy='MIXED', default_business_mode='TRADER' where id=?", f.branch);
            return null;
        });

        var purchase = transaction(f, () -> receipts.create(f.branch, receipt(producer.id(), product, "10")));
        transaction(f, () -> receipts.complete(purchase.id()));
        transaction(f, () -> {
            assertThat(jdbc.queryForObject("""
                    select count(*) from financial_movements
                    where organization_id=? and movement_type='PRODUCER_PURCHASE'
                      and reference_id=?
                    """, Long.class, f.org, purchase.id())).isEqualTo(1);
            assertThat(jdbc.queryForObject("""
                    select acquisition_type from lots where goods_receipt_id=?
                    """, String.class, purchase.id())).isEqualTo("PURCHASE");
            return null;
        });

        var consignmentRequest = new ConsignmentReceiptRequest(producer.id(), LocalDate.now(), "Entrusted stock",
                List.of(new ConsignmentReceiptItemRequest(product, new BigDecimal("7"), UnitOfMeasure.KG,
                        null, null, null, null, null)));
        var consignment = transaction(f, () -> consignments.create(f.branch, consignmentRequest));
        var completed = transaction(f, () -> consignments.complete(consignment.id()));
        transaction(f, () -> {
            assertThat(jdbc.queryForObject("""
                    select count(*) from financial_movements
                    where organization_id=? and movement_type='PRODUCER_PURCHASE'
                    """, Long.class, f.org)).isEqualTo(1);
            assertThat(jdbc.queryForObject("""
                    select count(*) from financial_movements where reference_id=?
                    """, Long.class, completed.id())).isZero();
            assertThat(jdbc.queryForObject("""
                    select acquisition_type from lots where consignment_receipt_id=?
                    """, String.class, completed.id())).isEqualTo("CONSIGNMENT");
            assertThat(jdbc.queryForObject("""
                    select count(*) from inventory_movements m join lots l on l.id=m.lot_id
                    where l.consignment_receipt_id=? and m.movement_type='CONSIGNMENT_RECEIPT'
                    """, Long.class, completed.id())).isEqualTo(1);
            return null;
        });

        transaction(f, () -> consignments.reverse(completed.id(),
                new ReverseConsignmentReceiptRequest("Test rollback of untouched custody stock")));
        transaction(f, () -> {
            assertThat(jdbc.queryForObject("""
                    select count(*) from financial_movements
                    where organization_id=? and movement_type='PRODUCER_PURCHASE'
                    """, Long.class, f.org)).isEqualTo(1);
            assertThat(jdbc.queryForObject("""
                    select count(*) from financial_movements where reference_id=?
                    """, Long.class, completed.id())).isZero();
            assertThat(jdbc.queryForObject("""
                    select count(*) from inventory_movements m join lots l on l.id=m.lot_id
                    where l.consignment_receipt_id=? and m.movement_type='CONSIGNMENT_RECEIPT_REVERSAL'
                    """, Long.class, completed.id())).isEqualTo(1);
            return null;
        });
    }

    @Test void hksConfigurationPersistsOnlyCiphertextAndRejectsCrossTenantWorkplaceMapping() {
        Fixture owner = fixture(), foreign = fixture();
        var credentials = new HksCredentialsRequest(
                "integration-private-user", "integration-private-password", "integration-private-service");
        var account = transaction(owner, () -> hksAccounts.create(
                new CreateHksAccountRequest("Primary HKS", "LOCAL-TEST-PROFILE", credentials)));
        assertThat(account.accountMode()).isEqualTo(HksAccountMode.READ_ONLY);
        assertThat(account.enabled()).isFalse();
        assertThat(account.configured()).isTrue();
        transaction(owner, () -> {
            byte[] ciphertext = jdbc.queryForObject(
                    "select credential_ciphertext from hks_accounts where id=?", byte[].class, account.id());
            byte[] nonce = jdbc.queryForObject(
                    "select credential_nonce from hks_accounts where id=?", byte[].class, account.id());
            assertThat(ciphertext).isNotNull().hasSizeGreaterThan(16);
            assertThat(nonce).isNotNull().hasSize(12);
            String encoded = Base64.getEncoder().encodeToString(ciphertext);
            assertThat(encoded).doesNotContain("integration-private-user",
                    "integration-private-password", "integration-private-service");
            assertThat(jdbc.queryForObject(
                    "select credential_key_version from hks_accounts where id=?", Integer.class, account.id()))
                    .isEqualTo(91);
            return null;
        });

        assertThatThrownBy(() -> transaction(owner, () -> hksWorkplaces.create(
                new CreateHksWorkplaceMappingRequest(account.id(), foreign.branch,
                        "DEPO", "fixture-external-id", "Fixture workplace"))))
                .isInstanceOf(HksResourceNotFoundException.class)
                .hasMessage("HKS resource not found");

        var mapping = transaction(owner, () -> hksWorkplaces.create(
                new CreateHksWorkplaceMappingRequest(account.id(), owner.branch,
                        "DEPO", "fixture-external-id", "Fixture workplace")));
        assertThat(mapping.active()).isFalse();
        var activated = transaction(owner, () -> hksWorkplaces.activate(mapping.id()));
        assertThat(activated.active()).isTrue();
    }

    @Test void insufficientStockRollsBackAllSaleEffectsAndCanBeRetriedAfterStockArrives() {
        Fixture f = fixture(); UUID product = product(f);
        var customer = transaction(f, () -> customers.create(f.org, customer("Customer")));
        var producer = transaction(f, () -> producers.create(f.org, producer("Producer")));
        var saved = transaction(f, () -> sales.create(f.branch, sale(customer.id(), product, "999")));
        assertThatThrownBy(() -> transaction(f, () -> sales.complete(saved.id())))
                .isInstanceOfSatisfying(InsufficientStockException.class, failure -> {
                    assertThat(failure.userMessage()).contains("DOMATES", "Talep edilen: 999 KG", "Kullanılabilir: 0 KG")
                            .doesNotContain(product.toString(), "Insufficient stock");
                });
        transaction(f, () -> {
            assertThat(jdbc.queryForObject("select status from sales where id=?", String.class, saved.id())).isEqualTo("DRAFT");
            assertThat(jdbc.queryForObject("select count(*) from inventory_movements where organization_id=?", Long.class, f.org)).isZero();
            assertThat(jdbc.queryForObject("select count(*) from financial_movements where organization_id=?", Long.class, f.org)).isZero();
            assertThat(jdbc.queryForObject("select count(*) from audit_events where entity_id=? and action='COMPLETE'", Long.class, saved.id())).isZero();
            receipts.complete(receipts.create(f.branch, receipt(producer.id(), product, "1000")).id());
            return null;
        });
        transaction(f, () -> sales.complete(saved.id()));
    }

    @Test void flywayRestartValidatesV43AndDoesNotReapplyIt() {
        // This schema is deliberately frozen at V43 by the class fixture above to rehearse the
        // populated V38->V43 upgrade in isolation. Pin the same target("43") here so later,
        // legitimately-pending migrations (e.g. V44+) are neither validated as out-of-place nor
        // executed by this restart check; only V43's own checksum and non-reapplication are proven.
        var flyway = Flyway.configure().dataSource(source).schemas(schema).defaultSchema(schema).target("43").load();
        assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("43");
        flyway.validate();
        assertThat(flyway.migrate().migrationsExecuted).isZero();
    }

    @Test void phaseFourClaimQuerySkipsLockedCommandAndRetainsTenantScope() throws Exception {
        Fixture owner = fixture();
        Fixture foreign = fixture();
        var producer = transaction(owner, () -> producers.create(owner.org, producer("Claim fixture producer")));
        UUID product = product(owner);
        var receipt = transaction(owner, () -> receipts.create(owner.branch, receipt(producer.id(), product, "1")));
        var account = transaction(owner, () -> hksAccounts.create(new CreateHksAccountRequest(
                "Claim fixture HKS", "LOCAL-TEST-PROFILE", new HksCredentialsRequest("synthetic-user", "synthetic-password", "synthetic-service"))));
        transaction(owner, () -> {
            hksAccounts.changeMode(account.id(), new UpdateHksAccountModeRequest(HksAccountMode.READ_WRITE, ACTOR_PASSWORD));
            hksAccounts.changeEnabled(account.id(), new UpdateHksAccountEnabledRequest(true));
            UUID notification = UUID.randomUUID();
            jdbc.update("""
                    insert into hks_notifications(id,organization_id,account_id,branch_id,source_type,source_id,
                    command_version,business_command_key,payload_hash,mapping_snapshot_hash,payload_schema_version,
                    payload_ciphertext,payload_nonce,payload_format_version,payload_key_version,status,attempt_count,
                    next_attempt_at,created_by_user_id,approved_by_user_id,approved_at,created_at,updated_at,version)
                    values(?,?,?,?,'GOODS_RECEIPT',?,1,?,?,?,1,?,?,1,1,'READY',0,now(),?,?,now(),now(),now(),0)
                    """, notification, owner.org, account.id(), owner.branch, receipt.id(),
                    "a".repeat(64), "b".repeat(64), "c".repeat(64), new byte[17], new byte[12], owner.actor, owner.actor);
            assertThat(hksNotifications.claimCandidates(java.time.Instant.now().plusSeconds(1), 10))
                    .extracting(com.halerp.backend.hks.domain.HksNotification::getId).contains(notification);
            return null;
        });
        transaction(foreign, () -> {
            assertThat(hksNotifications.findAllByOrganizationIdOrderByCreatedAtDesc(foreign.org)).isEmpty();
            return null;
        });
        CountDownLatch locked = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        try (var workers = Executors.newFixedThreadPool(2)) {
            var first = workers.submit(() -> transaction(owner, () -> {
                assertThat(hksNotifications.claimCandidates(java.time.Instant.now().plusSeconds(1), 10)).hasSize(1);
                locked.countDown();
                try { assertThat(release.await(10, TimeUnit.SECONDS)).isTrue(); }
                catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); throw new IllegalStateException(interrupted); }
                return null;
            }));
            assertThat(locked.await(10, TimeUnit.SECONDS)).isTrue();
            var second = workers.submit(() -> transaction(owner, () -> hksNotifications.claimCandidates(
                    java.time.Instant.now().plusSeconds(1), 10).size()));
            assertThat(second.get(10, TimeUnit.SECONDS)).isZero();
            release.countDown();
            first.get(10, TimeUnit.SECONDS);
        } finally { release.countDown(); }
        hksWriteProperties.setDispatchEnabled(true);
        try {
            var claim = transaction(owner, () -> hksDispatch.claimEligible()).getFirst();
            transaction(owner, () -> {
                assertThat(jdbc.queryForObject("select status from hks_notifications where id=?", String.class,
                        claim.notificationId())).isEqualTo("SENDING");
                assertThat(jdbc.queryForObject("select count(*) from hks_submission_attempts where notification_id=?",
                        Long.class, claim.notificationId())).isEqualTo(1);
                jdbc.update("update hks_notifications set lease_until=now()-interval '1 second' where id=?", claim.notificationId());
                return null;
            });
            assertThat(transaction(owner, () -> hksDispatch.recoverExpired())).isEqualTo(1);
            assertThat(transaction(owner, () -> hksNotifications.findByIdAndOrganizationId(claim.notificationId(), owner.org)
                    .orElseThrow().getStatus())).isEqualTo(HksNotificationStatus.RETRY_WAIT);
            var secondClaim = transaction(owner, () -> hksDispatch.claimEligible()).getFirst();
            assertThat(transaction(owner, () -> hksDispatch.markDispatchStarted(secondClaim))).isTrue();
            transaction(owner, () -> {
                jdbc.update("update hks_notifications set lease_until=now()-interval '1 second' where id=?", claim.notificationId());
                return null;
            });
            assertThat(transaction(owner, () -> hksDispatch.recoverExpired())).isEqualTo(1);
            assertThat(transaction(owner, () -> hksNotifications.findByIdAndOrganizationId(claim.notificationId(), owner.org)
                    .orElseThrow().getStatus())).isEqualTo(HksNotificationStatus.UNKNOWN_OUTCOME);
            assertThat(transaction(owner, () -> hksDispatch.claimEligible())).isEmpty();
        } finally { hksWriteProperties.setDispatchEnabled(false); }
    }

    private <T> T replay(Fixture f, String operation, Object request, Class<T> type, Supplier<T> create) {
        UUID key = UUID.randomUUID();
        T saved = transaction(f, () -> submissions.execute(key, operation, request, type, create));
        T repeated = transaction(f, () -> submissions.execute(key, operation, request, type,
                () -> { throw new AssertionError("A committed submission must not execute twice: " + operation); }));
        assertThat(repeated).usingRecursiveComparison().withComparatorForType(BigDecimal::compareTo, BigDecimal.class).isEqualTo(saved);
        return saved;
    }

    private UUID product(Fixture f) {
        return transaction(f, () -> {
            var product = new Product(entityManager.getReference(Organization.class, f.org), "TOMATO", "DOMATES", null, UnitOfMeasure.KG);
            entityManager.persist(product); entityManager.flush(); return product.getId();
        });
    }
    private static CreateGoodsReceiptRequest receipt(UUID producer, UUID product, String quantity) {
        return new CreateGoodsReceiptRequest(producer, LocalDate.now(), null, List.of(new CreateGoodsReceiptItemRequest(
                product, new BigDecimal(quantity), UnitOfMeasure.KG, null, null, null, null, BigDecimal.TEN, null)), Set.of());
    }
    private static CreateSaleRequest sale(UUID customer, UUID product, String quantity) {
        return new CreateSaleRequest(customer, LocalDate.now(), null, List.of(new CreateSaleItemRequest(
                product, new BigDecimal(quantity), UnitOfMeasure.KG, BigDecimal.TEN, null)), Set.of());
    }

    private Fixture fixture() {
        Fixture f = new Fixture(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        transaction(f, () -> {
            UUID company = UUID.randomUUID();
            jdbc.update("insert into organizations(id,name,code,active,created_at,updated_at) values(?,'Test organization',?,true,now(),now())", f.org, "TEST-" + f.org);
            jdbc.update("insert into companies(id,organization_id,name,active,created_at,updated_at) values(?,?,'Test company',true,now(),now())", company, f.org);
            jdbc.update("insert into branches(id,company_id,name,code,city,active,created_at,updated_at) values(?,?,'Test branch','MAIN','Test city',true,now(),now())", f.branch, company);
            jdbc.update("insert into app_users(id,organization_id,username,password_hash,first_name,last_name,active,created_at,updated_at) values(?,?,'test-actor',?,'Test','Actor',true,now(),now())", f.actor, f.org, passwordEncoder.encode(ACTOR_PASSWORD));
            return null;
        });
        return f;
    }

    private <T> T transaction(Fixture f, Supplier<T> work) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                new AuthenticatedUserPrincipal(f.actor, f.org, "test-actor", Set.of(UserRole.ORG_ADMIN)), null, List.of()));
        try {
            return new TransactionTemplate(transactionManager).execute(status -> {
                jdbc.execute("SET LOCAL search_path TO " + schema);
                return work.get();
            });
        } finally { SecurityContextHolder.clearContext(); }
    }
    private long count(String table, UUID org) {
        if (!Set.of("customers", "producers", "audit_events", "create_submissions").contains(table)) throw new IllegalArgumentException();
        return jdbc.queryForObject("select count(*) from " + table + " where organization_id=?", Long.class, org);
    }
    private void assertCreateAudit(Fixture f, UUID entity, String type, String number, String label) {
        entityManager.flush();
        var rows = jdbc.queryForList("select * from audit_events where organization_id=? and entity_id=? and action='CREATE'", f.org, entity);
        assertThat(rows).hasSize(1);
        var row = rows.getFirst();
        assertThat(row.get("actor_user_id")).isEqualTo(f.actor);
        assertThat(row.get("entity_type")).isEqualTo(type);
        assertThat(row.get("occurred_at")).isNotNull();
        assertThat(row.get("metadata_json").toString()).contains(number, label);
    }
    private static CreateCustomerRequest customer(String name) { return new CreateCustomerRequest(CustomerType.COMPANY, name, null,null,null,null,null,null,null,null); }
    private static CreateProducerRequest producer(String name) { return new CreateProducerRequest(ProducerType.COMPANY, name, null,null,null,null,null,null,null,null); }
    private record Fixture(UUID org, UUID actor, UUID branch) {}
}
