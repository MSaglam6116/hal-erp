package com.halerp.backend.hks;

import com.halerp.backend.customer.domain.Customer;
import com.halerp.backend.customer.domain.CustomerType;
import com.halerp.backend.customer.persistence.CustomerRepository;
import com.halerp.backend.hks.api.dto.*;
import com.halerp.backend.hks.application.HksAccountService;
import com.halerp.backend.hks.application.HksKunyeAllocationService;
import com.halerp.backend.hks.application.HksLotAssociationService;
import com.halerp.backend.hks.application.HksWorkplaceMappingService;
import com.halerp.backend.hks.domain.HksKunyeAllocationStatus;
import com.halerp.backend.hks.domain.HksLotAssociationStatus;
import com.halerp.backend.organization.domain.Branch;
import com.halerp.backend.organization.domain.Company;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.organization.persistence.CompanyRepository;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.producer.domain.Producer;
import com.halerp.backend.producer.domain.ProducerType;
import com.halerp.backend.producer.persistence.ProducerRepository;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.product.persistence.ProductRepository;
import com.halerp.backend.receiving.api.dto.CreateGoodsReceiptItemRequest;
import com.halerp.backend.receiving.api.dto.CreateGoodsReceiptRequest;
import com.halerp.backend.receiving.application.GoodsReceiptService;
import com.halerp.backend.sale.api.dto.CreateSaleItemRequest;
import com.halerp.backend.sale.api.dto.CreateSaleRequest;
import com.halerp.backend.sale.application.SaleService;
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

import static org.assertj.core.api.Assertions.*;

/**
 * A genuine two-transaction PostgreSQL race between {@code HksKunyeAllocationService.confirm()}
 * and {@code HksLotAssociationService.release()} contending for the very same
 * {@code HksLotAssociation} row, run against a disposable, isolated Flyway schema with real
 * service beans and real pessimistic locks (not mocks).
 *
 * <p><strong>Isolation:</strong> unlike an ad-hoc test against the shared {@code public} schema,
 * this class - like every other HKS Postgres constraint test in this package - migrates a
 * brand-new, uniquely-named schema up to the latest migration via {@link #isolated} and drops it
 * in {@link #cleanDisposableSchema}. Flyway, Hibernate/JPA and every raw JDBC statement here all
 * target that one schema; {@code public} is never touched, migrated, or written to. Every
 * transaction - including both racing threads - issues {@code SET LOCAL search_path TO <schema>}
 * as its first statement: several tables this test writes through (via real service calls) are
 * guarded by BEFORE INSERT/UPDATE triggers whose PL/pgSQL bodies resolve unqualified table names
 * (e.g. {@code sale_items}/{@code sales}, {@code business_number_sequences}) against the
 * <em>calling session's</em> search_path, not the schema Hibernate qualified the outer statement
 * with - the same fix already applied throughout {@code HksKunyeAllocationConstraintPostgresTests}
 * and {@code PreHksRemediationPostgresTests}.</p>
 *
 * <p>Fixture: künye K1 is ACTIVE-associated with exactly 3kg of Lot A and, separately, 20kg of a
 * second, untouched Lot B (so künye-wide capacity is 23kg). A real sale physically fulfills 3kg
 * entirely from Lot A. One thread confirms K1's regulatory allocation for that sale item (which
 * must lock Lot A's association to read its authoritative associatedQuantity); the other
 * simultaneously releases that same Lot A association. See the lock-order javadoc on
 * {@code HksKunyeAllocationService.allocatePhysicalBindings} and on
 * {@code HksLotAssociationService}'s class-level doc for why this can never deadlock and why both
 * outcomes asserted below are the only two internally-consistent ones.</p>
 */
@SpringBootTest
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class HksKunyeAllocationConfirmVsReleaseConcurrencyPostgresTests {
    private static final String SCHEMA = "hks_kab_race_" + UUID.randomUUID().toString().replace("-", "");
    private static final LocalDate DATE = LocalDate.of(2026, 9, 23);

    @Autowired OrganizationRepository organizations;
    @Autowired CompanyRepository companies;
    @Autowired BranchRepository branches;
    @Autowired CustomerRepository customers;
    @Autowired ProducerRepository producers;
    @Autowired ProductRepository products;
    @Autowired AppUserRepository users;
    @Autowired GoodsReceiptService receipts;
    @Autowired SaleService sales;
    @Autowired HksAccountService hksAccounts;
    @Autowired HksWorkplaceMappingService hksWorkplaces;
    @Autowired HksLotAssociationService lotAssociations;
    @Autowired HksKunyeAllocationService kunyeAllocations;
    @Autowired TransactionTemplate transactions;
    @Autowired JdbcTemplate jdbc;

    @DynamicPropertySource static void isolated(DynamicPropertyRegistry properties) {
        properties.add("spring.flyway.schemas", () -> SCHEMA);
        properties.add("spring.flyway.default-schema", () -> SCHEMA);
        properties.add("spring.jpa.properties.hibernate.default_schema", () -> SCHEMA);
        properties.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        properties.add("spring.datasource.hikari.connection-init-sql", () -> "SET search_path TO public");
        // Isolated test-only key. Production has no default and must supply its own versioned key.
        properties.add("halerp.hks.encryption.active-key-version", () -> "91");
        properties.add("halerp.hks.encryption.keys.91",
                () -> "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=");
    }

    @AfterAll void cleanDisposableSchema() {
        SecurityContextHolder.clearContext();
        if (!SCHEMA.matches("hks_kab_race_[a-f0-9]{32}")) throw new IllegalStateException("Unsafe test schema");
        jdbc.execute("DROP SCHEMA IF EXISTS " + SCHEMA + " CASCADE");
    }

    @Test void confirmAndReleaseOfTheSameAssociationRaceToExactlyOneOfTwoConsistentOutcomes() throws Exception {
        Fixture base = fixture();
        authenticate(base);
        Fixture f = withHksSetup(base);

        UUID lotA = receiveStock(f, "3");
        UUID lotB = receiveStock(f, "20");
        UUID saleItemId = draftAndCompleteSale(f, "3");

        HksLotAssociationResponse associationA = inSchema(() -> lotAssociations.create(f.accountId(),
                new CreateHksLotAssociationRequest(f.kunyeId(), lotA, new BigDecimal("3.000"), UnitOfMeasure.KG)));
        inSchema(() -> lotAssociations.create(f.accountId(),
                new CreateHksLotAssociationRequest(f.kunyeId(), lotB, new BigDecimal("20.000"), UnitOfMeasure.KG)));
        HksKunyeAllocationResponse allocation = inSchema(() -> kunyeAllocations.reserve(f.accountId(),
                new CreateHksKunyeAllocationRequest(f.kunyeId(), saleItemId, new BigDecimal("3.000"), UnitOfMeasure.KG)));

        List<Outcome> outcomes = concurrent(f,
                () -> kunyeAllocations.confirm(allocation.id()),
                () -> lotAssociations.release(associationA.id(), new ReleaseHksLotAssociationRequest("Race test release")));
        Outcome confirmOutcome = outcomes.get(0);
        Outcome releaseOutcome = outcomes.get(1);

        // Read the actually-committed database state - never the in-memory Outcome values - since
        // the whole point of this test is to prove what ended up durably persisted, not merely what
        // a service method returned in one thread's local view.
        long bindingCount = inSchema(() -> count("select count(*) from hks_kunye_allocation_lot_bindings where kunye_allocation_id=?", allocation.id()));
        String associationStatus = inSchema(() -> jdbc.queryForObject("select status from hks_lot_associations where id=?", String.class, associationA.id()));
        String allocationStatus = inSchema(() -> jdbc.queryForObject("select status from hks_kunye_allocations where id=?", String.class, allocation.id()));

        if (confirmOutcome.error() == null) {
            // Ordering: confirm() won the row lock race and committed its binding before release()
            // could act on the same row. The binding is permanent evidence and must remain valid and
            // untouched regardless of what release() subsequently does to the association that made
            // it eligible (point 4: immutable historical evidence; point 2: release() must never
            // invalidate already-recorded proof).
            assertThat(allocationStatus).isEqualTo(HksKunyeAllocationStatus.CONFIRMED.name());
            assertThat(bindingCount).isEqualTo(1);
            BigDecimal bound = inSchema(() -> jdbc.queryForObject(
                    "select bound_quantity from hks_kunye_allocation_lot_bindings where kunye_allocation_id=?",
                    BigDecimal.class, allocation.id()));
            assertThat(bound).isEqualByComparingTo("3.000");
            // release() may legitimately succeed or fail here depending on capacity: künye-wide
            // active coverage (3kg Lot A + 20kg Lot B = 23kg) minus the 3kg being released still
            // covers the 3kg now CONFIRMED-occupying this künye, so this specific fixture's numbers
            // mean release() is expected to succeed - but the invariant under test is the binding's
            // survival, not release()'s own outcome, per the task's capacity-invariant carve-out.
            if (releaseOutcome.error() == null) {
                assertThat(associationStatus).isEqualTo(HksLotAssociationStatus.RELEASED.name());
            } else {
                assertThat(associationStatus).isEqualTo(HksLotAssociationStatus.ACTIVE.name());
            }
        } else {
            // Ordering: release() won the row lock race and committed first. confirm()'s subsequent
            // (re-locked) read must observe the now-committed non-ACTIVE association and correctly
            // treat Lot A as no longer eligible evidence - never using a stale/mid-flight-invalidated
            // associatedQuantity, and never throwing a locking-infrastructure exception in place of
            // the genuine business rejection - so confirm() is cleanly rejected and creates no
            // binding using the released association at all.
            assertThat(confirmOutcome.error()).isInstanceOf(com.halerp.backend.hks.application.HksInvalidRequestException.class);
            assertThat(releaseOutcome.error()).isNull();
            assertThat(associationStatus).isEqualTo(HksLotAssociationStatus.RELEASED.name());
            assertThat(allocationStatus).isEqualTo(HksKunyeAllocationStatus.RESERVED.name());
            assertThat(bindingCount).isZero();
        }
    }

    private Fixture fixture() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String codeSuffix = suffix.toUpperCase(java.util.Locale.ROOT);
        return inSchema(() -> {
            Organization organization = organizations.save(new Organization("HKS KAB Race " + suffix, "HKSKABRACE-" + codeSuffix));
            Company company = companies.save(new Company(organization, "HKS Race Company", null, null, null, null, null));
            Branch branch = branches.save(new Branch(company, "Main", "MAIN-" + codeSuffix, "İstanbul", null, null, null));
            Customer customer = customers.save(new Customer(organization, CustomerType.INDIVIDUAL, "HKS Race Customer",
                    "10000000146", null, null, null, null, null, null, null));
            Producer producer = producers.save(new Producer(organization, ProducerType.INDIVIDUAL, "HKS Race Producer",
                    "12345678950", null, null, null, null, null, null, null));
            Product product = products.save(new Product(organization, "PRD-" + codeSuffix, "HKS Race Product", null, UnitOfMeasure.KG));
            AppUser user = users.save(new AppUser(organization, "admin-" + suffix, null,
                    "not-a-runtime-credential", "Race", "Tester", Set.of(UserRole.ORG_ADMIN)));
            return new Fixture(organization.getId(), branch.getId(), customer.getId(), producer.getId(),
                    product.getId(), user.getId(), user.getUsername(), null, null);
        });
    }

    /** Creates the HKS account, an approved/active workplace mapping, and a raw-inserted künye. */
    private Fixture withHksSetup(Fixture f) {
        HksAccountResponse account = inSchema(() -> hksAccounts.create(new CreateHksAccountRequest(
                "Race account " + f.organizationId(), null,
                new HksCredentialsRequest("race-user", "race-password", "race-service-password"))));
        HksWorkplaceMappingResponse mapping = inSchema(() -> hksWorkplaces.create(new CreateHksWorkplaceMappingRequest(
                account.id(), f.branchId(), "WORKPLACE", "EXT-" + f.organizationId(), "Race workplace")));
        inSchemaVoid(() -> hksWorkplaces.activate(mapping.id()));
        UUID kunyeId = UUID.randomUUID();
        inSchemaVoid(() -> jdbc.update("insert into hks_kunyes(id,organization_id,account_id,external_kunye_no,status,"
                        + "first_observed_at,last_observed_at,created_at,updated_at) "
                        + "values(?,?,?,?,'DISCOVERED',now(),now(),now(),now())",
                kunyeId, f.organizationId(), account.id(), "K-RACE-" + f.organizationId()));
        return new Fixture(f.organizationId(), f.branchId(), f.customerId(), f.producerId(), f.productId(),
                f.userId(), f.username(), account.id(), kunyeId);
    }

    private UUID receiveStock(Fixture f, String quantity) {
        return inSchema(() -> {
            var created = receipts.create(f.branchId(), new CreateGoodsReceiptRequest(f.producerId(), DATE, null,
                    List.of(new CreateGoodsReceiptItemRequest(f.productId(), new BigDecimal(quantity), UnitOfMeasure.KG,
                            null, null, null, null, BigDecimal.ONE, null)), Set.of()));
            receipts.complete(created.id());
            return jdbc.queryForObject("select id from lots where goods_receipt_id=?", UUID.class, created.id());
        });
    }

    private UUID draftAndCompleteSale(Fixture f, String quantity) {
        return inSchema(() -> {
            var sale = sales.create(f.branchId(), new CreateSaleRequest(f.customerId(), DATE, null,
                    List.of(new CreateSaleItemRequest(f.productId(), new BigDecimal(quantity), UnitOfMeasure.KG,
                            BigDecimal.TEN, null)), Set.of()));
            sales.complete(sale.id());
            return jdbc.queryForObject("select id from sale_items where sale_id=?", UUID.class, sale.id());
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

    /** Runs {@code work} inside one transaction with search_path pinned to this test's isolated schema. */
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

    private long count(String sql, Object... parameters) {
        return jdbc.queryForObject(sql, Long.class, parameters);
    }

    @FunctionalInterface
    private interface Operation { Object run(); }
    private record Outcome(Object value, Throwable error) {}
    private record Fixture(UUID organizationId, UUID branchId, UUID customerId, UUID producerId, UUID productId,
                            UUID userId, String username, UUID accountId, UUID kunyeId) {}
}
