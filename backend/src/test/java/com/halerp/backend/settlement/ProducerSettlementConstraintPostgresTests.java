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
import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.shared.security.AuthenticatedUserPrincipal;
import com.halerp.backend.user.domain.AppUser;
import com.halerp.backend.user.domain.UserRole;
import com.halerp.backend.user.persistence.AppUserRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.*;

/**
 * Exercises the V50 producer-consignment-settlement schema directly over JDBC: the at-most-one-
 * active-line-per-allocation partial unique index, the tenant-scope trigger on
 * {@code producer_settlement_lines} (mirrors V46/V47 - {@code sale_item_lot_allocations} has no
 * organization_id column of its own), the calculation-snapshot/line/deduction immutability triggers,
 * and the {@code producer_consignment_settlements} CHECK constraints.
 *
 * <p>Two real, physically-fulfilled consignment sale portions (one per organization) are built once
 * in {@link #seed()} via the real {@code ConsignmentReceiptService}/{@code SaleService} beans - not
 * mocks - to obtain genuine, FK-satisfying {@code sale_item_lot_allocations} rows without hand-
 * writing the far larger lots/sales/business-numbering fixture chain in raw SQL. Every
 * {@code producer_consignment_settlements}/{@code producer_settlement_lines}/
 * {@code producer_settlement_deductions} row exercised by an individual {@code @Test}, however, is
 * inserted directly over JDBC (bypassing {@code ProducerSettlementService} entirely) so each test can
 * freely construct the exact - including deliberately invalid - field combination its constraint
 * targets, independent of any Java-level business rule the service layer would otherwise enforce
 * first (e.g. {@code confirm()}'s net-payable-must-be-positive guard is an application rule, not a
 * database constraint, and is intentionally not exercised here).</p>
 *
 * <p>Every insert into {@code producer_consignment_settlements} fires {@code business_number_guard}
 * (assigns {@code settlement_number} when null) and every insert into either child table fires its
 * own tenant/immutability trigger; all of their PL/pgSQL bodies resolve table names unqualified
 * against the calling session's search_path (the same fix documented throughout
 * {@code HksKunyeAllocationConstraintPostgresTests}), so every statement here runs pinned to this
 * test's isolated schema via {@link #executeAsIsolatedSchema}/{@link #inSchema}.</p>
 */
@SpringBootTest
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ProducerSettlementConstraintPostgresTests {
    private static final String SCHEMA = "pcs_constraints_" + UUID.randomUUID().toString().replace("-", "");
    private static final LocalDate DATE = LocalDate.of(2026, 9, 1);

    @Autowired OrganizationRepository organizations;
    @Autowired CompanyRepository companies;
    @Autowired BranchRepository branches;
    @Autowired CustomerRepository customers;
    @Autowired ProducerRepository producers;
    @Autowired ProductRepository products;
    @Autowired AppUserRepository users;
    @Autowired ConsignmentReceiptService receipts;
    @Autowired SaleService sales;
    @Autowired TransactionTemplate transactions;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired JdbcTemplate jdbc;

    private Tenant tenantA;
    private Tenant tenantB;
    private UUID allocationA;
    private UUID allocationB;

    @DynamicPropertySource static void isolated(DynamicPropertyRegistry properties) {
        properties.add("spring.flyway.schemas", () -> SCHEMA);
        properties.add("spring.flyway.default-schema", () -> SCHEMA);
        properties.add("spring.jpa.properties.hibernate.default_schema", () -> SCHEMA);
        properties.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        properties.add("spring.datasource.hikari.connection-init-sql", () -> "SET search_path TO public");
    }

    @BeforeAll void seed() {
        tenantA = tenant("consA");
        tenantB = tenant("consB");
        allocationA = physicalConsignmentAllocation(tenantA, "10.000", "20.00");
        allocationB = physicalConsignmentAllocation(tenantB, "10.000", "20.00");
    }

    @AfterAll void cleanDisposableSchema() {
        SecurityContextHolder.clearContext();
        if (!SCHEMA.matches("pcs_constraints_[a-f0-9]{32}")) throw new IllegalStateException("Unsafe test schema");
        jdbc.execute("DROP SCHEMA IF EXISTS " + SCHEMA + " CASCADE");
    }

    @Test void atMostOneActiveLineCanEverExistForTheSamePhysicalAllocation() {
        UUID settlement1 = UUID.randomUUID();
        insertDraftSettlement(settlement1, tenantA, "200.00", "0.00", "0.00");
        UUID line1 = UUID.randomUUID();
        insertLine(line1, settlement1, allocationA, "10.000", "20.0000", "200.00", true);

        UUID settlement2 = UUID.randomUUID();
        insertDraftSettlement(settlement2, tenantA, "200.00", "0.00", "0.00");
        UUID duplicateActiveLine = UUID.randomUUID();
        assertThatThrownBy(() -> insertLine(duplicateActiveLine, settlement2, allocationA, "10.000", "20.0000", "200.00", true))
                .isInstanceOf(DataIntegrityViolationException.class);

        // An INACTIVE line for the very same allocation is fine (e.g. the frozen historical record
        // left behind once the first settlement is reversed) - the partial index only ever counts
        // active rows.
        UUID inactiveLine = UUID.randomUUID();
        insertLine(inactiveLine, settlement2, allocationA, "10.000", "20.0000", "200.00", false);
        assertThat(inSchema(() -> count(
                "select count(*) from producer_settlement_lines where sale_item_lot_allocation_id=? and active=true",
                allocationA))).isEqualTo(1);
    }

    @Test void tenantScopeTriggerRejectsALineWhoseAllocationBelongsToAnotherOrganization() {
        UUID settlementInTenantA = UUID.randomUUID();
        insertDraftSettlement(settlementInTenantA, tenantA, "200.00", "0.00", "0.00");
        UUID crossTenantLine = UUID.randomUUID();
        assertThatThrownBy(() -> insertLine(crossTenantLine, settlementInTenantA, allocationB, "10.000", "20.0000", "200.00", true))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(inSchema(() -> count("select count(*) from producer_settlement_lines where id=?", crossTenantLine))).isZero();
    }

    @Test void calculationSnapshotIsImmutableOnceTheSettlementLeavesDraft() {
        UUID settlement = UUID.randomUUID();
        insertConfirmedSettlement(settlement, tenantA, "300.00", "30.00", "0.00");
        assertThatThrownBy(() -> executeAsIsolatedSchema(() -> jdbc.update(
                "update producer_consignment_settlements set gross_proceeds_amount=400.00, net_payable_amount=370.00 where id=?",
                settlement))).isInstanceOf(DataIntegrityViolationException.class);
        // Ordinary lifecycle writes untouched by the guard (e.g. notes) still succeed.
        executeAsIsolatedSchema(() -> jdbc.update("update producer_consignment_settlements set notes='reviewed' where id=?", settlement));
        assertThat(jdbc.queryForObject("select notes from " + SCHEMA + ".producer_consignment_settlements where id=?",
                String.class, settlement)).isEqualTo("reviewed");
    }

    @Test void aSettlementLineSnapshotIsImmutableAndCanOnlyTransitionActiveToInactive() {
        UUID settlement = UUID.randomUUID();
        insertDraftSettlement(settlement, tenantA, "150.00", "0.00", "0.00");
        UUID allocation = physicalConsignmentAllocation(tenantA, "5.000", "30.00");
        UUID line = UUID.randomUUID();
        insertLine(line, settlement, allocation, "5.000", "30.0000", "150.00", true);

        assertThatThrownBy(() -> executeAsIsolatedSchema(() -> jdbc.update(
                "update producer_settlement_lines set quantity=6.000 where id=?", line)))
                .isInstanceOf(DataIntegrityViolationException.class);

        executeAsIsolatedSchema(() -> jdbc.update("update producer_settlement_lines set active=false where id=?", line));
        assertThatThrownBy(() -> executeAsIsolatedSchema(() -> jdbc.update(
                "update producer_settlement_lines set active=true where id=?", line)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test void aSettlementLineCannotBeDeletedOnceItsSettlementLeavesDraft() {
        UUID settlement = UUID.randomUUID();
        insertConfirmedSettlement(settlement, tenantA, "200.00", "0.00", "0.00");
        UUID allocation = physicalConsignmentAllocation(tenantA, "10.000", "20.00");
        UUID line = UUID.randomUUID();
        insertLine(line, settlement, allocation, "10.000", "20.0000", "200.00", true);

        assertThatThrownBy(() -> executeAsIsolatedSchema(() -> jdbc.update(
                "delete from producer_settlement_lines where id=?", line)))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Contrast: a DRAFT settlement's own line can still be freely deleted (recalculation).
        UUID draftSettlement = UUID.randomUUID();
        insertDraftSettlement(draftSettlement, tenantA, "200.00", "0.00", "0.00");
        UUID draftAllocation = physicalConsignmentAllocation(tenantA, "10.000", "20.00");
        UUID draftLine = UUID.randomUUID();
        insertLine(draftLine, draftSettlement, draftAllocation, "10.000", "20.0000", "200.00", true);
        executeAsIsolatedSchema(() -> jdbc.update("delete from producer_settlement_lines where id=?", draftLine));
        assertThat(inSchema(() -> count("select count(*) from producer_settlement_lines where id=?", draftLine))).isZero();
    }

    @Test void aDeductionCannotBeDeletedOnceItsSettlementLeavesDraft() {
        UUID settlement = UUID.randomUUID();
        insertConfirmedSettlement(settlement, tenantA, "300.00", "0.00", "25.00");
        UUID deduction = UUID.randomUUID();
        insertDeduction(deduction, settlement, "OTHER", "Transport fee", "25.00");

        assertThatThrownBy(() -> executeAsIsolatedSchema(() -> jdbc.update(
                "delete from producer_settlement_deductions where id=?", deduction)))
                .isInstanceOf(DataIntegrityViolationException.class);

        UUID draftSettlement = UUID.randomUUID();
        insertDraftSettlement(draftSettlement, tenantA, "300.00", "0.00", "25.00");
        UUID draftDeduction = UUID.randomUUID();
        insertDeduction(draftDeduction, draftSettlement, "OTHER", "Transport fee", "25.00");
        executeAsIsolatedSchema(() -> jdbc.update("delete from producer_settlement_deductions where id=?", draftDeduction));
        assertThat(inSchema(() -> count("select count(*) from producer_settlement_deductions where id=?", draftDeduction))).isZero();
    }

    @Test void commissionRateAndFixedAmountAreMutuallyExclusiveAndRangeChecked() {
        UUID both = UUID.randomUUID();
        assertThatThrownBy(() -> executeAsIsolatedSchema(() -> jdbc.update(
                "insert into producer_consignment_settlements(id,organization_id,company_id,branch_id,producer_id,"
                        + "settlement_number,cutoff_date,status,commission_rate_percent,commission_fixed_amount,"
                        + "gross_proceeds_amount,commission_amount,deductions_total,net_payable_amount,created_by_user_id,"
                        + "created_at,updated_at) "
                        + "values(?,?,?,?,?,null,?,'DRAFT',10.00,5.00,0.00,0.00,0.00,0.00,?,now(),now())",
                both, tenantA.organizationId(), tenantA.companyId(), tenantA.branchId(), tenantA.producerId(), DATE, tenantA.userId())))
                .isInstanceOf(DataIntegrityViolationException.class);

        UUID outOfRange = UUID.randomUUID();
        assertThatThrownBy(() -> executeAsIsolatedSchema(() -> jdbc.update(
                "insert into producer_consignment_settlements(id,organization_id,company_id,branch_id,producer_id,"
                        + "settlement_number,cutoff_date,status,commission_rate_percent,"
                        + "gross_proceeds_amount,commission_amount,deductions_total,net_payable_amount,created_by_user_id,"
                        + "created_at,updated_at) "
                        + "values(?,?,?,?,?,null,?,'DRAFT',101.00,0.00,0.00,0.00,0.00,?,now(),now())",
                outOfRange, tenantA.organizationId(), tenantA.companyId(), tenantA.branchId(), tenantA.producerId(), DATE, tenantA.userId())))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test void netPayableMustAlwaysEqualGrossMinusCommissionMinusDeductions() {
        UUID inconsistent = UUID.randomUUID();
        assertThatThrownBy(() -> executeAsIsolatedSchema(() -> jdbc.update(
                "insert into producer_consignment_settlements(id,organization_id,company_id,branch_id,producer_id,"
                        + "settlement_number,cutoff_date,status,gross_proceeds_amount,commission_amount,deductions_total,"
                        + "net_payable_amount,created_by_user_id,created_at,updated_at) "
                        + "values(?,?,?,?,?,null,?,'DRAFT',100.00,10.00,0.00,95.00,?,now(),now())",
                inconsistent, tenantA.organizationId(), tenantA.companyId(), tenantA.branchId(), tenantA.producerId(), DATE, tenantA.userId())))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test void financialMovementsAcceptsProducerSettlementAndItsReversalWithTheCorrectSign() {
        UUID account = insertFinancialAccount(tenantA);
        UUID settlementId = UUID.randomUUID();
        UUID positive = UUID.randomUUID();
        executeAsIsolatedSchema(() -> jdbc.update("insert into financial_movements(id,organization_id,financial_account_id,"
                        + "movement_type,amount,movement_date,reference_type,reference_id,description,created_at) "
                        + "values(?,?,?,'PRODUCER_SETTLEMENT',180.00,?,'PRODUCER_SETTLEMENT',?,?,now())",
                positive, tenantA.organizationId(), account, DATE, settlementId, "Settlement"));

        UUID negativeRejected = UUID.randomUUID();
        assertThatThrownBy(() -> executeAsIsolatedSchema(() -> jdbc.update("insert into financial_movements(id,organization_id,"
                        + "financial_account_id,movement_type,amount,movement_date,reference_type,reference_id,description,created_at) "
                        + "values(?,?,?,'PRODUCER_SETTLEMENT',-180.00,?,'PRODUCER_SETTLEMENT',?,?,now())",
                negativeRejected, tenantA.organizationId(), account, DATE, UUID.randomUUID(), "Bad sign")))
                .isInstanceOf(DataIntegrityViolationException.class);

        UUID reversal = UUID.randomUUID();
        executeAsIsolatedSchema(() -> jdbc.update("insert into financial_movements(id,organization_id,financial_account_id,"
                        + "movement_type,amount,movement_date,reference_type,reference_id,description,reversal_of_movement_id,created_at) "
                        + "values(?,?,?,'PRODUCER_SETTLEMENT_REVERSAL',-180.00,?,'PRODUCER_SETTLEMENT',?,?,?,now())",
                reversal, tenantA.organizationId(), account, DATE, settlementId, "Reversal", positive));

        // uk_financial_movements_source: a second PRODUCER_SETTLEMENT posting for the same
        // settlement is rejected outright - exactly-once posting is a database guarantee, not merely
        // an application-level short-circuit.
        UUID duplicatePosting = UUID.randomUUID();
        assertThatThrownBy(() -> executeAsIsolatedSchema(() -> jdbc.update("insert into financial_movements(id,organization_id,"
                        + "financial_account_id,movement_type,amount,movement_date,reference_type,reference_id,description,created_at) "
                        + "values(?,?,?,'PRODUCER_SETTLEMENT',180.00,?,'PRODUCER_SETTLEMENT',?,?,now())",
                duplicatePosting, tenantA.organizationId(), account, DATE, settlementId, "Duplicate")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // ---- fixture construction -------------------------------------------------------------

    private Tenant tenant(String label) {
        String code = UUID.randomUUID().toString().substring(0, 8).toUpperCase(java.util.Locale.ROOT);
        return inSchema(() -> {
            Organization organization = organizations.save(new Organization("PCS Constraints " + label, "PCSCON-" + code));
            Company company = companies.save(new Company(organization, "Company " + label, null, null, null, null, null));
            Branch branch = new Branch(company, "Branch " + label, "BR-" + code, "İstanbul", null, null, null);
            branch.configureOperatingMode(OperatingModePolicy.COMMISSION_AGENT_ONLY, BusinessMode.COMMISSION_AGENT);
            branch = branches.save(branch);
            Customer customer = customers.save(new Customer(organization, CustomerType.INDIVIDUAL, "Customer " + label,
                    "10000000146", null, null, null, null, null, null, null));
            Producer producer = producers.save(new Producer(organization, ProducerType.INDIVIDUAL, "Producer " + label,
                    "12345678950", null, null, null, null, null, null, null));
            Product product = products.save(new Product(organization, "PRD-" + code, "Product " + label, null, UnitOfMeasure.KG));
            AppUser user = users.save(new AppUser(organization, "admin-" + code, null, "not-a-runtime-credential",
                    "Test", "Tester", Set.of(UserRole.ORG_ADMIN)));
            return new Tenant(organization.getId(), company.getId(), branch.getId(), customer.getId(), producer.getId(),
                    product.getId(), user.getId(), user.getUsername());
        });
    }

    /** Completes a real consignment receipt then a real sale fully fulfilled from it; returns the resulting allocation id. */
    private UUID physicalConsignmentAllocation(Tenant tenant, String quantity, String unitPrice) {
        authenticate(tenant);
        return inSchema(() -> {
            var receipt = receipts.create(tenant.branchId(), new ConsignmentReceiptRequest(tenant.producerId(), DATE, null,
                    List.of(new ConsignmentReceiptItemRequest(tenant.productId(), new BigDecimal(quantity), UnitOfMeasure.KG,
                            null, null, null, null, null))));
            receipts.complete(receipt.id());
            var sale = sales.create(tenant.branchId(), new CreateSaleRequest(tenant.customerId(), DATE, null,
                    List.of(new CreateSaleItemRequest(tenant.productId(), new BigDecimal(quantity), UnitOfMeasure.KG,
                            new BigDecimal(unitPrice), null)), Set.of()));
            sales.complete(sale.id());
            return jdbc.queryForObject("select sila.id from sale_item_lot_allocations sila "
                    + "join sale_items si on si.id=sila.sale_item_id where si.sale_id=?", UUID.class, sale.id());
        });
    }

    private void authenticate(Tenant tenant) {
        var principal = new AuthenticatedUserPrincipal(tenant.userId(), tenant.organizationId(), tenant.username(),
                Set.of(UserRole.ORG_ADMIN));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(principal, null,
                List.of(new SimpleGrantedAuthority("ROLE_ORG_ADMIN"))));
    }

    private void insertDraftSettlement(UUID id, Tenant tenant, String gross, String commission, String deductions) {
        BigDecimal net = new BigDecimal(gross).subtract(new BigDecimal(commission)).subtract(new BigDecimal(deductions));
        executeAsIsolatedSchema(() -> jdbc.update("insert into producer_consignment_settlements(id,organization_id,company_id,"
                        + "branch_id,producer_id,settlement_number,cutoff_date,status,gross_proceeds_amount,commission_amount,"
                        + "deductions_total,net_payable_amount,created_by_user_id,created_at,updated_at) "
                        + "values(?,?,?,?,?,null,?,'DRAFT',?,?,?,?,?,now(),now())",
                id, tenant.organizationId(), tenant.companyId(), tenant.branchId(), tenant.producerId(), DATE,
                new BigDecimal(gross), new BigDecimal(commission), new BigDecimal(deductions), net, tenant.userId()));
    }

    private void insertConfirmedSettlement(UUID id, Tenant tenant, String gross, String commission, String deductions) {
        BigDecimal net = new BigDecimal(gross).subtract(new BigDecimal(commission)).subtract(new BigDecimal(deductions));
        executeAsIsolatedSchema(() -> jdbc.update("insert into producer_consignment_settlements(id,organization_id,company_id,"
                        + "branch_id,producer_id,settlement_number,cutoff_date,status,gross_proceeds_amount,commission_amount,"
                        + "deductions_total,net_payable_amount,created_by_user_id,confirmed_by_user_id,confirmed_at,created_at,updated_at) "
                        + "values(?,?,?,?,?,null,?,'CONFIRMED',?,?,?,?,?,?,now(),now(),now())",
                id, tenant.organizationId(), tenant.companyId(), tenant.branchId(), tenant.producerId(), DATE,
                new BigDecimal(gross), new BigDecimal(commission), new BigDecimal(deductions), net, tenant.userId(), tenant.userId()));
    }

    private void insertLine(UUID id, UUID settlementId, UUID allocationId, String quantity, String unitPrice,
            String grossProceeds, boolean active) {
        executeAsIsolatedSchema(() -> jdbc.update("insert into producer_settlement_lines(id,settlement_id,"
                        + "sale_item_lot_allocation_id,quantity,unit_price,gross_proceeds_amount,active,created_at) "
                        + "values(?,?,?,?,?,?,?,now())",
                id, settlementId, allocationId, new BigDecimal(quantity), new BigDecimal(unitPrice),
                new BigDecimal(grossProceeds), active));
    }

    private void insertDeduction(UUID id, UUID settlementId, String category, String description, String amount) {
        executeAsIsolatedSchema(() -> jdbc.update("insert into producer_settlement_deductions(id,settlement_id,category,"
                        + "description,amount,created_at) values(?,?,?,?,?,now())",
                id, settlementId, category, description, new BigDecimal(amount)));
    }

    private UUID insertFinancialAccount(Tenant tenant) {
        UUID id = UUID.randomUUID();
        executeAsIsolatedSchema(() -> jdbc.update("insert into financial_accounts(id,organization_id,party_type,party_id,"
                        + "created_at) values(?,?,'PRODUCER',?,now())",
                id, tenant.organizationId(), tenant.producerId()));
        return id;
    }

    private void executeAsIsolatedSchema(Runnable work) {
        new TransactionTemplate(transactionManager).execute(status -> {
            jdbc.execute("SET LOCAL search_path TO " + SCHEMA);
            work.run();
            return null;
        });
    }

    private <T> T inSchema(Supplier<T> work) {
        return transactions.execute(status -> {
            jdbc.execute("SET LOCAL search_path TO " + SCHEMA);
            return work.get();
        });
    }

    private long count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Long.class, args);
    }

    private record Tenant(UUID organizationId, UUID companyId, UUID branchId, UUID customerId, UUID producerId,
                           UUID productId, UUID userId, String username) {}
}
