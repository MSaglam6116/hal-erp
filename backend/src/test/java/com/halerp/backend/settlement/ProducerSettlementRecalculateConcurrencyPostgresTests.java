package com.halerp.backend.settlement;

import com.halerp.backend.consignment.api.dto.ConsignmentReceiptItemRequest;
import com.halerp.backend.consignment.api.dto.ConsignmentReceiptRequest;
import com.halerp.backend.consignment.application.ConsignmentReceiptService;
import com.halerp.backend.customer.domain.Customer;
import com.halerp.backend.customer.domain.CustomerType;
import com.halerp.backend.customer.persistence.CustomerRepository;
import com.halerp.backend.organization.domain.Branch;
import com.halerp.backend.organization.domain.BusinessMode;
import com.halerp.backend.organization.domain.Company;
import com.halerp.backend.organization.domain.OperatingModePolicy;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.organization.persistence.CompanyRepository;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.producer.domain.Producer;
import com.halerp.backend.producer.domain.ProducerType;
import com.halerp.backend.producer.persistence.ProducerRepository;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.product.persistence.ProductRepository;
import com.halerp.backend.sale.api.dto.CreateSaleItemRequest;
import com.halerp.backend.sale.api.dto.CreateSaleRequest;
import com.halerp.backend.sale.application.SaleService;
import com.halerp.backend.settlement.api.dto.CreateProducerSettlementRequest;
import com.halerp.backend.settlement.api.dto.ProducerSettlementResponse;
import com.halerp.backend.settlement.application.ProducerSettlementService;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.shared.security.AuthenticatedUserPrincipal;
import com.halerp.backend.user.domain.AppUser;
import com.halerp.backend.user.domain.UserRole;
import com.halerp.backend.user.persistence.AppUserRepository;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.*;

/**
 * A genuine two-transaction PostgreSQL race between two concurrent
 * {@code ProducerSettlementService.createDraft} calls for the very same producer/branch/cutoff-date
 * - and therefore the very same single eligible physical consignment sale portion (one
 * {@code SaleItemLotAllocation}) - run with real service beans and the real database-level
 * {@code uk_producer_settlement_lines_allocation_active} partial unique index (not mocks). This is
 * the "two concurrent overlapping settlements" scenario: the physical sale portion must never end up
 * claimed by two active settlement lines, regardless of which transaction's INSERT wins the row race.
 *
 * <p>Follows the exact isolation convention of every other Phase 5 Postgres concurrency test in this
 * codebase (see {@code HksKunyeAllocationConfirmVsReleaseConcurrencyPostgresTests}): an isolated,
 * disposable Flyway schema, every transaction pinning {@code search_path} to it first (trigger bodies
 * - business numbering, tenant-scope enforcement - resolve unqualified table names against the
 * calling session's search_path, not Hibernate's schema-qualified SQL), and assertions made against
 * the actually-committed database state rather than either thread's in-memory return value.</p>
 */
@SpringBootTest
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ProducerSettlementRecalculateConcurrencyPostgresTests {
    private static final String SCHEMA = "pcs_recalc_race_" + UUID.randomUUID().toString().replace("-", "");
    private static final LocalDate RECEIPT_DATE = LocalDate.of(2026, 9, 1);
    private static final LocalDate SALE_DATE = LocalDate.of(2026, 9, 2);
    private static final LocalDate CUTOFF_DATE = LocalDate.of(2026, 9, 23);

    @Autowired OrganizationRepository organizations;
    @Autowired CompanyRepository companies;
    @Autowired BranchRepository branches;
    @Autowired CustomerRepository customers;
    @Autowired ProducerRepository producers;
    @Autowired ProductRepository products;
    @Autowired AppUserRepository users;
    @Autowired ConsignmentReceiptService receipts;
    @Autowired SaleService sales;
    @Autowired ProducerSettlementService settlementService;
    @Autowired TransactionTemplate transactions;
    @Autowired JdbcTemplate jdbc;

    @DynamicPropertySource static void isolated(DynamicPropertyRegistry properties) {
        properties.add("spring.flyway.schemas", () -> SCHEMA);
        properties.add("spring.flyway.default-schema", () -> SCHEMA);
        properties.add("spring.jpa.properties.hibernate.default_schema", () -> SCHEMA);
        properties.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        properties.add("spring.datasource.hikari.connection-init-sql", () -> "SET search_path TO public");
    }

    @AfterAll void cleanDisposableSchema() {
        SecurityContextHolder.clearContext();
        if (!SCHEMA.matches("pcs_recalc_race_[a-f0-9]{32}")) throw new IllegalStateException("Unsafe test schema");
        jdbc.execute("DROP SCHEMA IF EXISTS " + SCHEMA + " CASCADE");
    }

    @Test void concurrentDraftsForTheSamePortionRaceToExactlyOneClaimingAnActiveLine() throws Exception {
        Fixture f = fixture();
        authenticate(f);
        completeConsignmentReceipt(f, "8.000");
        completeSale(f, "8.000", "35.00");
        UUID allocationId = inSchema(() -> jdbc.queryForObject(
                "select sila.id from sale_item_lot_allocations sila join sale_items si on si.id=sila.sale_item_id "
                        + "join sales s on s.id=si.sale_id where s.branch_id=?", UUID.class, f.branchId()));

        CreateProducerSettlementRequest request = new CreateProducerSettlementRequest(f.producerId(), CUTOFF_DATE,
                new BigDecimal("15"), null, null);
        List<Outcome> outcomes = concurrent(f,
                () -> settlementService.createDraft(f.branchId(), request),
                () -> settlementService.createDraft(f.branchId(), request));
        Outcome first = outcomes.get(0);
        Outcome second = outcomes.get(1);

        // Read committed state, not either thread's in-memory return value: the invariant under test
        // is what ended up durably persisted.
        long activeLinesForThisAllocation = inSchema(() -> count(
                "select count(*) from producer_settlement_lines where sale_item_lot_allocation_id=? and active=true",
                allocationId));
        long settlementsCreated = inSchema(() -> count(
                "select count(*) from producer_consignment_settlements where branch_id=? and producer_id=? and cutoff_date=?",
                f.branchId(), f.producerId(), CUTOFF_DATE));

        assertThat(activeLinesForThisAllocation).isEqualTo(1);
        boolean bothSucceeded = first.error() == null && second.error() == null;
        boolean exactlyOneFailedWithConflict = (first.error() != null) ^ (second.error() != null);
        assertThat(bothSucceeded || exactlyOneFailedWithConflict).isTrue();
        if (bothSucceeded) {
            // Both createDraft calls committed (the loser's own recalculation simply read an empty
            // eligible set once the winner's line had already committed first) - two settlement rows
            // exist, but only one ever holds the line.
            assertThat(settlementsCreated).isEqualTo(2);
            ProducerSettlementResponse winner = ((ProducerSettlementResponse) first.value()).lines().isEmpty()
                    ? (ProducerSettlementResponse) second.value() : (ProducerSettlementResponse) first.value();
            ProducerSettlementResponse loser = winner == first.value() ? (ProducerSettlementResponse) second.value()
                    : (ProducerSettlementResponse) first.value();
            assertThat(winner.lines()).hasSize(1);
            assertThat(loser.lines()).isEmpty();
        } else {
            // One createDraft's whole transaction (including its own settlement row) rolled back
            // after its INSERT lost the unique-index race - the database never carries a half-formed
            // settlement with no matching line for this scenario.
            Outcome failed = first.error() != null ? first : second;
            Outcome succeeded = first.error() != null ? second : first;
            assertThat(failed.error())
                    .isInstanceOf(com.halerp.backend.settlement.application.ProducerSettlementConflictException.class);
            assertThat(settlementsCreated).isEqualTo(1);
            assertThat(((ProducerSettlementResponse) succeeded.value()).lines()).hasSize(1);
        }
    }

    @Test void saleCancellationAndSettlementConfirmationSerializeWithoutStaleConfirmedPayable() throws Exception {
        Fixture f = fixture();
        authenticate(f);
        completeConsignmentReceipt(f, "8.000");
        UUID saleId = completeSale(f, "8.000", "35.00");
        ProducerSettlementResponse draft = inSchema(() -> settlementService.createDraft(f.branchId(),
                new CreateProducerSettlementRequest(f.producerId(), CUTOFF_DATE, new BigDecimal("15"), null, null)));

        List<Outcome> outcomes = concurrent(f,
                () -> settlementService.confirm(draft.id()),
                () -> sales.cancel(saleId));

        assertThat(outcomes.get(1).error()).isNull();
        String settlementStatus = inSchema(() -> jdbc.queryForObject(
                "select status from producer_consignment_settlements where id=?", String.class, draft.id()));
        String saleStatus = inSchema(() -> jdbc.queryForObject(
                "select status from sales where id=?", String.class, saleId));
        assertThat(saleStatus).isEqualTo("CANCELLED");
        assertThat(settlementStatus).isIn("DRAFT", "NEEDS_REVIEW");
        long posted = inSchema(() -> count(
                "select count(*) from financial_movements where reference_type='PRODUCER_SETTLEMENT' and reference_id=?",
                draft.id()));
        if (settlementStatus.equals("DRAFT")) {
            assertThat(posted).isZero();
            assertThat(inSchema(() -> jdbc.queryForObject(
                    "select gross_proceeds_amount from producer_consignment_settlements where id=?",
                    BigDecimal.class, draft.id()))).isEqualByComparingTo("0.00");
        } else {
            assertThat(posted).isEqualTo(1);
        }
    }

    private Fixture fixture() {
        String codeSuffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase(java.util.Locale.ROOT);
        return inSchema(() -> {
            Organization organization = organizations.save(new Organization("PCS Recalc Race", "PCSRR-" + codeSuffix));
            Company company = companies.save(new Company(organization, "PCS Race Company", null, null, null, null, null));
            Branch branch = new Branch(company, "Main", "MAIN-" + codeSuffix, "İstanbul", null, null, null);
            branch.configureOperatingMode(OperatingModePolicy.COMMISSION_AGENT_ONLY, BusinessMode.COMMISSION_AGENT);
            branch = branches.save(branch);
            Customer customer = customers.save(new Customer(organization, CustomerType.INDIVIDUAL, "PCS Race Customer",
                    "10000000146", null, null, null, null, null, null, null));
            Producer producer = producers.save(new Producer(organization, ProducerType.INDIVIDUAL, "PCS Race Producer",
                    "12345678950", null, null, null, null, null, null, null));
            Product product = products.save(new Product(organization, "PRD-" + codeSuffix, "PCS Race Product", null, UnitOfMeasure.KG));
            AppUser user = users.save(new AppUser(organization, "admin-" + codeSuffix, null,
                    "not-a-runtime-credential", "Race", "Tester", Set.of(UserRole.ORG_ADMIN)));
            return new Fixture(organization.getId(), branch.getId(), customer.getId(), producer.getId(),
                    product.getId(), user.getId(), user.getUsername());
        });
    }

    private void completeConsignmentReceipt(Fixture f, String quantity) {
        inSchemaVoid(() -> {
            var created = receipts.create(f.branchId(), new ConsignmentReceiptRequest(f.producerId(), RECEIPT_DATE, null,
                    List.of(new ConsignmentReceiptItemRequest(f.productId(), new BigDecimal(quantity), UnitOfMeasure.KG,
                            null, null, null, null, null))));
            receipts.complete(created.id());
        });
    }

    private UUID completeSale(Fixture f, String quantity, String unitPrice) {
        return inSchema(() -> {
            var created = sales.create(f.branchId(), new CreateSaleRequest(f.customerId(), SALE_DATE, null,
                    List.of(new CreateSaleItemRequest(f.productId(), new BigDecimal(quantity), UnitOfMeasure.KG,
                            new BigDecimal(unitPrice), null)), Set.of()));
            sales.complete(created.id());
            return created.id();
        });
    }

    private List<Outcome> concurrent(Fixture f, Operation first, Operation second) throws Exception {
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Outcome> left = executor.submit(() -> inIndependentTransaction(f, ready, start, first));
            Future<Outcome> right = executor.submit(() -> inIndependentTransaction(f, ready, start, second));
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            return List.of(left.get(20, TimeUnit.SECONDS), right.get(20, TimeUnit.SECONDS));
        } finally {
            start.countDown();
            executor.shutdownNow();
            assertThat(executor.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
        }
    }

    private Outcome inIndependentTransaction(Fixture f, CountDownLatch ready, CountDownLatch start, Operation operation) {
        authenticate(f);
        try {
            Object value = transactions.execute(status -> {
                jdbc.execute("SET LOCAL search_path TO " + SCHEMA);
                ready.countDown();
                try {
                    if (!start.await(10, TimeUnit.SECONDS)) throw new AssertionError("Concurrent start timed out");
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError("Concurrent worker interrupted", exception);
                }
                return operation.run();
            });
            return new Outcome(value, null);
        } catch (Throwable error) {
            return new Outcome(null, error);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private void authenticate(Fixture f) {
        var principal = new AuthenticatedUserPrincipal(f.userId(), f.organizationId(), f.username(), Set.of(UserRole.ORG_ADMIN));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(principal, null,
                List.of(new SimpleGrantedAuthority("ROLE_ORG_ADMIN"))));
    }

    private <T> T inSchema(Supplier<T> work) {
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

    private long count(String sql, Object... parameters) {
        return jdbc.queryForObject(sql, Long.class, parameters);
    }

    @FunctionalInterface
    private interface Operation { Object run(); }
    private record Outcome(Object value, Throwable error) {}
    private record Fixture(UUID organizationId, UUID branchId, UUID customerId, UUID producerId, UUID productId,
                            UUID userId, String username) {}
}
