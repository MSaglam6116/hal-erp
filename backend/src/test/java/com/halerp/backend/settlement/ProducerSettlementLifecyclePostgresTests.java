package com.halerp.backend.settlement;

import com.halerp.backend.consignment.api.dto.ConsignmentReceiptItemRequest;
import com.halerp.backend.consignment.api.dto.ConsignmentReceiptRequest;
import com.halerp.backend.consignment.api.dto.ConsignmentReceiptResponse;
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
import com.halerp.backend.sale.api.dto.SaleResponse;
import com.halerp.backend.sale.application.SaleService;
import com.halerp.backend.settlement.api.dto.CreateProducerSettlementRequest;
import com.halerp.backend.settlement.api.dto.ProducerSettlementResponse;
import com.halerp.backend.settlement.api.dto.ReverseProducerSettlementRequest;
import com.halerp.backend.settlement.application.ProducerSettlementService;
import com.halerp.backend.settlement.domain.ProducerSettlementStatus;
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
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.*;

/**
 * A real, end-to-end, service-level (no mocks) exercise of Phase 5F over an isolated PostgreSQL
 * schema migrated to the latest version: a completed {@code ConsignmentReceiptService} receipt (no
 * purchase payable), a completed sale that physically FIFO-allocates against the resulting
 * CONSIGNMENT lot (the existing {@code SaleItemLotAllocation} ledger, unmodified), a draft
 * {@code ProducerConsignmentSettlement} whose gross/commission/net snapshot is computed by
 * {@code ProducerSettlementService} from that real allocation, confirmation (posting exactly one
 * {@code PRODUCER_SETTLEMENT} financial movement, idempotently), and reversal (deactivating the
 * line and posting the compensating {@code PRODUCER_SETTLEMENT_REVERSAL}). Also verifies the
 * {@code SaleService.cancel} to {@code ProducerSettlementService.flagForCancelledAllocations} hook.
 *
 * <p>Follows the exact isolation convention of every other Phase 5 Postgres test in this codebase
 * (see {@code HksKunyeAllocationConfirmVsReleaseConcurrencyPostgresTests}): a uniquely-named,
 * disposable schema migrated up by Flyway via {@link #isolated}, dropped in
 * {@link #cleanDisposableSchema}, with every transaction pinning {@code search_path} to that schema
 * first via {@link #inSchema}/{@link #inSchemaVoid} so that BEFORE INSERT/UPDATE trigger bodies
 * (business numbering, tenant-scope enforcement) resolve unqualified table names correctly.</p>
 */
@SpringBootTest
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ProducerSettlementLifecyclePostgresTests {
    private static final String SCHEMA = "pcs_lifecycle_" + UUID.randomUUID().toString().replace("-", "");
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
        if (!SCHEMA.matches("pcs_lifecycle_[a-f0-9]{32}")) throw new IllegalStateException("Unsafe test schema");
        jdbc.execute("DROP SCHEMA IF EXISTS " + SCHEMA + " CASCADE");
    }

    @Test void consignmentReceiptCompletionNeverPostsAProducerPurchaseMovement() {
        Fixture f = fixture("noppurchase");
        authenticate(f);
        ConsignmentReceiptResponse receipt = completeConsignmentReceipt(f, "5.000");

        long producerPurchaseMovements = inSchema(() -> count(
                "select count(*) from financial_movements where reference_type='CONSIGNMENT_RECEIPT' and reference_id=?",
                receipt.id()));
        assertThat(producerPurchaseMovements).isZero();
    }

    @Test void draftComputesGrossCommissionAndNetFromTheRealPhysicalAllocationThenConfirmIsIdempotent() {
        Fixture f = fixture("confirm");
        authenticate(f);
        completeConsignmentReceipt(f, "5.000");
        completeSale(f, "5.000", "40.00");

        ProducerSettlementResponse draft = inSchema(() -> settlementService.createDraft(f.branchId(),
                new CreateProducerSettlementRequest(f.producerId(), CUTOFF_DATE, new BigDecimal("10"), null, null)));
        // gross = 5 x 40.00 = 200.00 ; commission = 10% = 20.00 ; net = 180.00
        assertThat(draft.grossProceedsAmount()).isEqualByComparingTo("200.00");
        assertThat(draft.commissionAmount()).isEqualByComparingTo("20.00");
        assertThat(draft.netPayableAmount()).isEqualByComparingTo("180.00");
        assertThat(draft.status()).isEqualTo(ProducerSettlementStatus.DRAFT);
        assertThat(draft.lines()).hasSize(1);

        ProducerSettlementResponse confirmed = inSchema(() -> settlementService.confirm(draft.id()));
        assertThat(confirmed.status()).isEqualTo(ProducerSettlementStatus.CONFIRMED);
        assertThat(inSchema(() -> count("select count(*) from financial_movements where reference_type='PRODUCER_SETTLEMENT' "
                + "and reference_id=? and movement_type='PRODUCER_SETTLEMENT' and amount=180.00", confirmed.id())))
                .isEqualTo(1);

        // Idempotent: confirming an already-CONFIRMED settlement again posts nothing further.
        ProducerSettlementResponse secondConfirm = inSchema(() -> settlementService.confirm(draft.id()));
        assertThat(secondConfirm.status()).isEqualTo(ProducerSettlementStatus.CONFIRMED);
        assertThat(inSchema(() -> count("select count(*) from financial_movements where reference_type='PRODUCER_SETTLEMENT' and reference_id=?",
                confirmed.id()))).isEqualTo(1);
    }

    @Test void reverseDeactivatesTheLineAndPostsACompensatingReversalMovement() {
        Fixture f = fixture("reverse");
        authenticate(f);
        completeConsignmentReceipt(f, "3.000");
        completeSale(f, "3.000", "50.00");
        ProducerSettlementResponse draft = inSchema(() -> settlementService.createDraft(f.branchId(),
                new CreateProducerSettlementRequest(f.producerId(), CUTOFF_DATE, null, new BigDecimal("10.00"), null)));
        ProducerSettlementResponse confirmed = inSchema(() -> settlementService.confirm(draft.id()));
        // gross = 3 x 50.00 = 150.00 ; commission = fixed 10.00 ; net = 140.00
        assertThat(confirmed.netPayableAmount()).isEqualByComparingTo("140.00");

        ProducerSettlementResponse reversed = inSchema(() -> settlementService.reverse(draft.id(),
                new ReverseProducerSettlementRequest("Recorded in error")));

        assertThat(reversed.status()).isEqualTo(ProducerSettlementStatus.REVERSED);
        assertThat(reversed.lines()).allSatisfy(line -> assertThat(line.active()).isFalse());
        // FinancialLedgerService.reverseMovement() links a reversal row to its ORIGINAL movement via
        // reversal_of_movement_id (reference_type/reference_id on the reversal row itself are always
        // the generic FINANCIAL_MOVEMENT_REFERENCE/original-movement-id pair, never the settlement's
        // own reference pair) - so the reversal must be found through the original PRODUCER_SETTLEMENT
        // row's id, not by re-querying reference_type='PRODUCER_SETTLEMENT' on the reversal itself.
        assertThat(inSchema(() -> count("select count(*) from financial_movements where movement_type='PRODUCER_SETTLEMENT_REVERSAL' "
                + "and amount=-140.00 and reversal_of_movement_id=(select id from financial_movements "
                + "where reference_type='PRODUCER_SETTLEMENT' and reference_id=? and movement_type='PRODUCER_SETTLEMENT')",
                confirmed.id())))
                .isEqualTo(1);
        // The physical allocation is free again: a brand-new settlement can claim it.
        List<UUID> eligibleAfterReversal = inSchema(() -> settlementService
                .findEligible(f.branchId(), f.producerId(), CUTOFF_DATE).stream()
                .map(com.halerp.backend.settlement.api.dto.EligibleConsignmentSalePortionResponse::saleItemLotAllocationId)
                .toList());
        assertThat(eligibleAfterReversal).hasSize(1);
    }

    @Test void cancellingTheUnderlyingSaleAfterConfirmationFlagsTheSettlementForReviewRatherThanSilentlyCorrectingIt() {
        Fixture f = fixture("cancelflag");
        authenticate(f);
        completeConsignmentReceipt(f, "2.000");
        SaleResponse sale = completeSale(f, "2.000", "25.00");
        ProducerSettlementResponse draft = inSchema(() -> settlementService.createDraft(f.branchId(),
                new CreateProducerSettlementRequest(f.producerId(), CUTOFF_DATE, new BigDecimal("0"), null, null)));
        ProducerSettlementResponse confirmed = inSchema(() -> settlementService.confirm(draft.id()));
        assertThat(confirmed.status()).isEqualTo(ProducerSettlementStatus.CONFIRMED);

        inSchemaVoid(() -> sales.cancel(sale.id()));

        ProducerSettlementResponse afterCancellation = inSchema(() -> settlementService.get(draft.id()));
        assertThat(afterCancellation.status()).isEqualTo(ProducerSettlementStatus.NEEDS_REVIEW);
        // The already-posted PRODUCER_SETTLEMENT movement is untouched: this phase implements no
        // automatic compensating correction, only a safe routing to manual review.
        assertThat(inSchema(() -> count("select count(*) from financial_movements where reference_type='PRODUCER_SETTLEMENT' "
                + "and reference_id=? and movement_type='PRODUCER_SETTLEMENT'", draft.id()))).isEqualTo(1);
    }

    @Test void aDraftSettlementNeverIncludesAPortionAlreadyClaimedActiveByAnotherSettlement() {
        Fixture f = fixture("nodouble");
        authenticate(f);
        completeConsignmentReceipt(f, "4.000");
        completeSale(f, "4.000", "30.00");
        ProducerSettlementResponse first = inSchema(() -> settlementService.createDraft(f.branchId(),
                new CreateProducerSettlementRequest(f.producerId(), CUTOFF_DATE, new BigDecimal("5"), null, null)));
        assertThat(first.lines()).hasSize(1);
        inSchema(() -> settlementService.confirm(first.id()));

        ProducerSettlementResponse second = inSchema(() -> settlementService.createDraft(f.branchId(),
                new CreateProducerSettlementRequest(f.producerId(), CUTOFF_DATE, new BigDecimal("5"), null, null)));

        assertThat(second.lines()).isEmpty();
        assertThat(second.grossProceedsAmount()).isEqualByComparingTo("0.00");
    }

    private Fixture fixture(String suffix) {
        String codeSuffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase(java.util.Locale.ROOT);
        return inSchema(() -> {
            Organization organization = organizations.save(new Organization("PCS Lifecycle " + suffix, "PCSLC-" + codeSuffix));
            Company company = companies.save(new Company(organization, "PCS Company", null, null, null, null, null));
            Branch branch = new Branch(company, "Main", "MAIN-" + codeSuffix, "İstanbul", null, null, null);
            branch.configureOperatingMode(OperatingModePolicy.COMMISSION_AGENT_ONLY, BusinessMode.COMMISSION_AGENT);
            branch = branches.save(branch);
            Customer customer = customers.save(new Customer(organization, CustomerType.INDIVIDUAL, "PCS Customer",
                    "10000000146", null, null, null, null, null, null, null));
            Producer producer = producers.save(new Producer(organization, ProducerType.INDIVIDUAL, "PCS Producer",
                    "12345678950", null, null, null, null, null, null, null));
            Product product = products.save(new Product(organization, "PRD-" + codeSuffix, "PCS Product", null, UnitOfMeasure.KG));
            AppUser user = users.save(new AppUser(organization, "admin-" + codeSuffix, null,
                    "not-a-runtime-credential", "PCS", "Tester", Set.of(UserRole.ORG_ADMIN)));
            return new Fixture(organization.getId(), branch.getId(), customer.getId(), producer.getId(),
                    product.getId(), user.getId(), user.getUsername());
        });
    }

    private ConsignmentReceiptResponse completeConsignmentReceipt(Fixture f, String quantity) {
        return inSchema(() -> {
            ConsignmentReceiptResponse created = receipts.create(f.branchId(), new ConsignmentReceiptRequest(
                    f.producerId(), RECEIPT_DATE, null,
                    List.of(new ConsignmentReceiptItemRequest(f.productId(), new BigDecimal(quantity), UnitOfMeasure.KG,
                            null, null, null, null, null))));
            return receipts.complete(created.id());
        });
    }

    private SaleResponse completeSale(Fixture f, String quantity, String unitPrice) {
        return inSchema(() -> {
            SaleResponse created = sales.create(f.branchId(), new CreateSaleRequest(f.customerId(), SALE_DATE, null,
                    List.of(new CreateSaleItemRequest(f.productId(), new BigDecimal(quantity), UnitOfMeasure.KG,
                            new BigDecimal(unitPrice), null)), Set.of()));
            return sales.complete(created.id());
        });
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

    private record Fixture(UUID organizationId, UUID branchId, UUID customerId, UUID producerId, UUID productId,
                            UUID userId, String username) {}
}
