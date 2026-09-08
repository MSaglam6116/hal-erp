package com.halerp.backend.hardening;

import com.halerp.backend.BackendApplication;
import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.AuditAction;
import com.halerp.backend.audit.domain.AuditEntityType;
import com.halerp.backend.customer.domain.Customer;
import com.halerp.backend.customer.domain.CustomerType;
import com.halerp.backend.customer.persistence.CustomerRepository;
import com.halerp.backend.financial.api.dto.CreateCustomerCollectionRequest;
import com.halerp.backend.financial.application.FinancialQueryService;
import com.halerp.backend.financial.application.FinancialTransactionService;
import com.halerp.backend.financial.application.InvalidFinancialTransactionStateException;
import com.halerp.backend.financial.domain.PaymentMethod;
import com.halerp.backend.inventory.api.dto.StockTransferItemRequest;
import com.halerp.backend.inventory.api.dto.StockTransferRequest;
import com.halerp.backend.inventory.application.StockTransferConflictException;
import com.halerp.backend.inventory.application.StockTransferService;
import com.halerp.backend.onboarding.application.ImportBatchService;
import com.halerp.backend.onboarding.application.ImportCoordinator;
import com.halerp.backend.onboarding.application.OnboardingReconciliationService;
import com.halerp.backend.onboarding.application.OpeningCorrectionService;
import com.halerp.backend.onboarding.domain.ImportBatchStatus;
import com.halerp.backend.onboarding.domain.ImportType;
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
import com.halerp.backend.report.application.OperationalReportService;
import com.halerp.backend.sale.api.dto.CreateSaleItemRequest;
import com.halerp.backend.sale.api.dto.CreateSaleRequest;
import com.halerp.backend.sale.application.InsufficientStockException;
import com.halerp.backend.sale.application.SaleService;
import com.halerp.backend.shared.application.InvalidDateRangeException;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.shared.security.AuthenticatedUserPrincipal;
import com.halerp.backend.treasury.api.dto.CreateTreasuryAccountRequest;
import com.halerp.backend.treasury.api.dto.CreateTreasuryTransferRequest;
import com.halerp.backend.treasury.api.dto.TreasuryOpeningBalanceRequest;
import com.halerp.backend.treasury.application.TreasuryAccountService;
import com.halerp.backend.treasury.application.TreasuryConflictException;
import com.halerp.backend.treasury.application.TreasuryTransferService;
import com.halerp.backend.treasury.domain.TreasuryAccountType;
import com.halerp.backend.user.domain.AppUser;
import com.halerp.backend.user.domain.UserRole;
import com.halerp.backend.user.persistence.AppUserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@SpringBootTest(classes = BackendApplication.class, properties = {
        "halerp.test.context=p41-hardening",
        "spring.datasource.hikari.connection-init-sql=SET search_path TO public"
})
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class P41HardeningPostgresTests {
    private static final LocalDate DATE = LocalDate.of(2026, 9, 5);
    private final Set<UUID> fixtureOrganizations = ConcurrentHashMap.newKeySet();

    @Autowired OrganizationRepository organizations;
    @Autowired CompanyRepository companies;
    @Autowired BranchRepository branches;
    @Autowired CustomerRepository customers;
    @Autowired ProducerRepository producers;
    @Autowired ProductRepository products;
    @Autowired AppUserRepository users;
    @Autowired GoodsReceiptService receipts;
    @Autowired SaleService sales;
    @Autowired StockTransferService stockTransfers;
    @Autowired TreasuryAccountService treasuryAccounts;
    @Autowired TreasuryTransferService treasuryTransfers;
    @Autowired FinancialTransactionService financialTransactions;
    @Autowired FinancialQueryService financialQueries;
    @Autowired OperationalReportService operationalReports;
    @Autowired ImportBatchService importBatches;
    @Autowired ImportCoordinator importCoordinator;
    @Autowired OnboardingReconciliationService reconciliation;
    @Autowired OpeningCorrectionService corrections;
    @Autowired TransactionTemplate transactions;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean AuditService audit;

    @BeforeAll
    void cleanInterruptedFixtures() {
        jdbc.queryForList("select id from organizations where code like 'P41-%'", UUID.class)
                .forEach(this::deleteFixture);
    }

    @AfterEach
    void cleanCommittedFixtures() {
        SecurityContextHolder.clearContext();
        fixtureOrganizations.forEach(this::deleteFixture);
        fixtureOrganizations.clear();
    }

    @Test
    void financialOpeningReconciliationTracksCustomerReversalReplacementAndTenantScope() {
        Fixture first = fixture("customer", "10000000146", "12345678950");
        authenticate(first);
        UUID original = importOpening(first, ImportType.CUSTOMER_OPENING_BALANCE,
                "national_id;tax_number;amount;reason\r\n" + first.customerNationalId() + ";;100000;İlk açılış\r\n");
        assertThat(reconciliation.get().customerOpeningBalanceTotal()).isEqualByComparingTo("100000.00");

        corrections.reverseFinancial(original, DATE, "Yanlış açılış düzeltmesi");
        assertThat(reconciliation.get().customerOpeningBalanceTotal()).isEqualByComparingTo("0.00");

        UUID replacement = importOpening(first, ImportType.CUSTOMER_OPENING_BALANCE,
                "national_id;tax_number;amount;reason\r\n" + first.customerNationalId() + ";;75000;Düzeltilmiş açılış\r\n");
        assertThat(replacement).isNotEqualTo(original);
        assertThat(reconciliation.get().customerOpeningBalanceTotal()).isEqualByComparingTo("75000.00");
        assertThat(reconciliation.get().imports().get(ImportType.CUSTOMER_OPENING_BALANCE).imported()).isEqualTo(2);

        Fixture other = fixture("other", "10000000146", "12345678950");
        authenticate(other);
        importOpening(other, ImportType.CUSTOMER_OPENING_BALANCE,
                "national_id;tax_number;amount;reason\r\n" + other.customerNationalId() + ";;999999;Diğer tenant\r\n");
        authenticate(first);
        assertThat(reconciliation.get().customerOpeningBalanceTotal()).isEqualByComparingTo("75000.00");
    }

    @Test
    void financialOpeningReconciliationTracksProducerReversal() {
        Fixture fixture = fixture("producer", "10000000146", "12345678950");
        authenticate(fixture);
        UUID original = importOpening(fixture, ImportType.PRODUCER_OPENING_BALANCE,
                "national_id;tax_number;amount;reason\r\n" + fixture.producerNationalId() + ";;45000;Müstahsil açılışı\r\n");
        assertThat(reconciliation.get().producerOpeningBalanceTotal()).isEqualByComparingTo("45000.00");

        corrections.reverseFinancial(original, DATE, "Müstahsil açılış düzeltmesi");
        assertThat(reconciliation.get().producerOpeningBalanceTotal()).isEqualByComparingTo("0.00");
    }

    @Test
    void inventoryOpeningReconciliationTracksReversalAndCorrectedReplacement() {
        Fixture fixture = fixture("inventory", "10000000146", "12345678950");
        authenticate(fixture);
        UUID original = importOpening(fixture, ImportType.OPENING_INVENTORY,
                inventoryCsv(fixture, "10", "2.5000", "İlk stok"));
        assertThat(jdbc.queryForObject("select lot_number from lots where opening_inventory_id=?",String.class,original)).isEqualTo("LOT-000001");
        var before = reconciliation.get().openingInventory().getFirst();
        assertThat(before.totalQuantity()).isEqualByComparingTo("10.000");
        assertThat(before.knownCostQuantity()).isEqualByComparingTo("10.000");

        corrections.reverseInventory(original, DATE, "Stok açılış düzeltmesi");
        assertThat(reconciliation.get().openingInventory()).isEmpty();

        importOpening(fixture, ImportType.OPENING_INVENTORY,
                inventoryCsv(fixture, "6", "", "Düzeltilmiş stok"));
        var corrected = reconciliation.get().openingInventory().getFirst();
        assertThat(jdbc.queryForList("select lot_number from lots where organization_id=? order by lot_number",String.class,fixture.organizationId()))
                .containsExactly("LOT-000001","LOT-000002");
        assertThat(corrected.totalQuantity()).isEqualByComparingTo("6.000");
        assertThat(corrected.knownCostQuantity()).isEqualByComparingTo("0.000");
        assertThat(corrected.unknownCostQuantity()).isEqualByComparingTo("6.000");
    }

    @Test
    void invalidDateServicesUseExplicitClientRequestException() {
        Fixture fixture = fixture("dates", "10000000146", "12345678950");
        authenticate(fixture);
        LocalDate from = DATE.plusDays(1);
        assertThatThrownBy(() -> sales.search(fixture.sourceBranchId(), null, from, DATE,
                null, null, 0, 25)).isInstanceOf(InvalidDateRangeException.class);
        assertThatThrownBy(() -> receipts.search(fixture.sourceBranchId(), null, from, DATE,
                null, null, 0, 25)).isInstanceOf(InvalidDateRangeException.class);
        assertThatThrownBy(() -> financialQueries.customerStatement(fixture.customerId(), from, DATE,
                null, 0, 25)).isInstanceOf(InvalidDateRangeException.class);
        assertThatThrownBy(() -> operationalReports.summary(fixture.sourceBranchId(), from, DATE))
                .isInstanceOf(InvalidDateRangeException.class);
    }

    @Test
    void importedPartiesReceiveAutomaticNumbersAndMatchingPreservesThemWithoutDuplicates() {
        Fixture fixture=fixture("numbered-import","10000000146","12345678950");
        authenticate(fixture);
        for (ImportType type:List.of(ImportType.CUSTOMER,ImportType.PRODUCER)) {
            String table=type==ImportType.CUSTOMER?"customers":"producers";
            String prefix=type==ImportType.CUSTOMER?"MUS":"URE";
            String csv="type;name\r\nCOMPANY;Imported numbering fixture\r\n";
            UUID created=importOpening(fixture,type,csv);
            assertThat(jdbc.queryForObject("select business_number from "+table+" where id=?",String.class,created)).isEqualTo(prefix+"-000002");
            var duplicate=importBatches.upload(type,null,new MockMultipartFile("file","same.csv","text/csv",csv.getBytes(StandardCharsets.UTF_8)));
            var row=importBatches.rows(duplicate.id(),0,10).content().getFirst();
            assertThat(row.matchedEntityId()).isEqualTo(created);
            importBatches.decide(duplicate.id(),row.id(),com.halerp.backend.onboarding.domain.ImportDecision.MATCH_EXISTING);
            assertThat(importCoordinator.confirm(duplicate.id()).status()).isEqualTo(ImportBatchStatus.COMPLETED);
            assertThat(importBatches.rows(duplicate.id(),0,10).content().getFirst().importedEntityId()).isEqualTo(created);
            assertThat(count("select count(*) from "+table+" where organization_id=?",fixture.organizationId())).isEqualTo(2);
            assertThat(jdbc.queryForObject("select business_number from "+table+" where id=?",String.class,created)).isEqualTo(prefix+"-000002");
        }
    }

    @Test
    void concurrentSaleCompletionCannotOversellOrPartiallyPostRejectedSale() throws Exception {
        Fixture fixture = fixture("sale-race", "10000000146", "12345678950");
        authenticate(fixture);
        UUID lot = receiveStock(fixture, "SALE-RACE-RECEIPT", "10");
        UUID first = draftSale(fixture, "SALE-RACE-A", "8");
        UUID second = draftSale(fixture, "SALE-RACE-B", "8");

        List<Outcome> outcomes = concurrent(fixture, () -> sales.complete(first), () -> sales.complete(second));

        assertOneSuccessAndOneFailure(outcomes, InsufficientStockException.class);
        assertThat(decimal("select coalesce(sum(quantity),0) from inventory_movements where lot_id=?", lot))
                .isEqualByComparingTo("2.000");
        assertThat(count("select count(*) from sales where id in (?,?) and status='COMPLETED'", first, second)).isEqualTo(1);
        assertThat(count("select count(*) from sales where id in (?,?) and status='DRAFT'", first, second)).isEqualTo(1);
        assertThat(count("select count(*) from sale_item_lot_allocations a join sale_items i on i.id=a.sale_item_id where i.sale_id in (?,?)", first, second)).isEqualTo(1);
        assertThat(decimal("select coalesce(sum(a.quantity),0) from sale_item_lot_allocations a join sale_items i on i.id=a.sale_item_id where i.sale_id in (?,?)", first, second)).isEqualByComparingTo("8.000");
        assertThat(count("select count(*) from inventory_movements where lot_id=? and movement_type='SALE'", lot)).isEqualTo(1);
        assertThat(count("select count(*) from financial_movements where reference_type='SALE' and reference_id in (?,?) and movement_type='CUSTOMER_SALE'", first, second)).isEqualTo(1);
        verify(audit, times(1)).record(eq(fixture.organizationId()), eq(fixture.sourceBranchId()),
                eq(AuditEntityType.SALE), any(), eq(AuditAction.COMPLETE), anyMap());
    }

    @Test
    void concurrentTreasuryTransfersCannotOverdrawOrPartiallyPost() throws Exception {
        Fixture fixture = fixture("treasury-race", "10000000146", "12345678950");
        authenticate(fixture);
        UUID source = treasuryAccount("SRC", fixture.sourceBranchId());
        UUID destination = treasuryAccount("DST", fixture.destinationBranchId());
        treasuryAccounts.opening(source, new TreasuryOpeningBalanceRequest(new BigDecimal("100"), DATE, "Test açılışı"));

        CreateTreasuryTransferRequest first = new CreateTreasuryTransferRequest( source, destination,
                new BigDecimal("80"), DATE, null);
        CreateTreasuryTransferRequest second = new CreateTreasuryTransferRequest( source, destination,
                new BigDecimal("80"), DATE, null);
        List<Outcome> outcomes = concurrent(fixture, () -> treasuryTransfers.create(first), () -> treasuryTransfers.create(second));

        assertOneSuccessAndOneFailure(outcomes, TreasuryConflictException.class);
        assertThat(decimal("select coalesce(sum(amount),0) from treasury_movements where treasury_account_id=?", source)).isEqualByComparingTo("20.00");
        assertThat(decimal("select coalesce(sum(amount),0) from treasury_movements where treasury_account_id=?", destination)).isEqualByComparingTo("80.00");
        assertThat(count("select count(*) from treasury_transfers where source_account_id=? and status='COMPLETED'", source)).isEqualTo(1);
        assertThat(count("select count(*) from treasury_movements where treasury_account_id=? and movement_type='TREASURY_TRANSFER_OUT'", source)).isEqualTo(1);
        assertThat(count("select count(*) from treasury_movements where treasury_account_id=? and movement_type='TREASURY_TRANSFER_IN'", destination)).isEqualTo(1);
        verify(audit, times(1)).record(eq(fixture.organizationId()), isNull(),
                eq(AuditEntityType.TREASURY_TRANSFER), any(), eq(AuditAction.CREATE), anyMap());
    }

    @Test
    void concurrentStockTransfersCannotOversellOrCreateDestinationArtifactsForRejectedTransfer() throws Exception {
        Fixture fixture = fixture("transfer-race", "10000000146", "12345678950");
        authenticate(fixture);
        UUID sourceLot = receiveStock(fixture, "TRANSFER-RACE-RECEIPT", "10");
        UUID first = draftTransfer(fixture, "STOCK-TR-A", "8");
        UUID second = draftTransfer(fixture, "STOCK-TR-B", "8");

        List<Outcome> outcomes = concurrent(fixture, () -> stockTransfers.complete(first), () -> stockTransfers.complete(second));

        assertOneSuccessAndOneFailure(outcomes, StockTransferConflictException.class);
        assertThat(decimal("select coalesce(sum(quantity),0) from inventory_movements where lot_id=?", sourceLot)).isEqualByComparingTo("2.000");
        assertThat(decimal("select coalesce(sum(m.quantity),0) from inventory_movements m where m.branch_id=? and m.product_id=?", fixture.destinationBranchId(), fixture.productId())).isEqualByComparingTo("8.000");
        assertThat(count("select count(*) from stock_transfers where id in (?,?) and status='COMPLETED'", first, second)).isEqualTo(1);
        assertThat(count("select count(*) from stock_transfers where id in (?,?) and status='DRAFT'", first, second)).isEqualTo(1);
        assertThat(count("select count(*) from stock_transfer_allocations a join stock_transfer_items i on i.id=a.transfer_item_id where i.transfer_id in (?,?)", first, second)).isEqualTo(1);
        assertThat(count("select count(*) from lots where branch_id=? and origin_type='STOCK_TRANSFER' and source_lot_id=?", fixture.destinationBranchId(), sourceLot)).isEqualTo(1);
        verify(audit, times(1)).record(eq(fixture.organizationId()), eq(fixture.sourceBranchId()),
                eq(AuditEntityType.STOCK_TRANSFER), any(), eq(AuditAction.COMPLETE), anyMap());
    }

    @Test
    void concurrentCollectionCancellationCreatesExactlyOneLedgerAndTreasuryReversal() throws Exception {
        Fixture fixture = fixture("cancel-race", "10000000146", "12345678950");
        authenticate(fixture);
        UUID cash = treasuryAccount("CANCEL-CASH", fixture.sourceBranchId());
        UUID collection = financialTransactions.createCollection(fixture.customerId(),
                new CreateCustomerCollectionRequest(fixture.sourceBranchId(), cash, new BigDecimal("40"), DATE,
                        PaymentMethod.CASH, "COLL-RACE", null)).id();

        List<Outcome> outcomes = concurrent(fixture, () -> financialTransactions.cancelCollection(collection),
                () -> financialTransactions.cancelCollection(collection));

        assertOneSuccessAndOneFailure(outcomes, InvalidFinancialTransactionStateException.class);
        assertThat(jdbc.queryForObject("select status from customer_collections where id=?", String.class, collection)).isEqualTo("CANCELLED");
        assertThat(decimal("select coalesce(sum(amount),0) from treasury_movements where treasury_account_id=?", cash)).isEqualByComparingTo("0.00");
        assertThat(count("select count(*) from treasury_movements where reference_type='CUSTOMER_COLLECTION' and reference_id=? and movement_type='CUSTOMER_COLLECTION_REVERSAL'", collection)).isEqualTo(1);
        assertThat(decimal("select coalesce(sum(amount),0) from financial_movements where reference_type in ('CUSTOMER_COLLECTION','FINANCIAL_MOVEMENT') and (reference_id=? or reversal_of_movement_id=(select id from financial_movements where reference_type='CUSTOMER_COLLECTION' and reference_id=?))", collection, collection)).isEqualByComparingTo("0.00");
        assertThat(count("select count(*) from financial_movements where movement_type='CUSTOMER_COLLECTION_REVERSAL' and reversal_of_movement_id=(select id from financial_movements where reference_type='CUSTOMER_COLLECTION' and reference_id=?)", collection)).isEqualTo(1);
        verify(audit, times(1)).record(eq(fixture.organizationId()), eq(fixture.sourceBranchId()),
                eq(AuditEntityType.CUSTOMER_COLLECTION), eq(collection), eq(AuditAction.CANCEL), anyMap());
    }

    private Fixture fixture(String label, String customerNationalId, String producerNationalId) {
        String suffix = label + "-" + UUID.randomUUID().toString().substring(0, 8);
        String codeSuffix = suffix.toUpperCase(java.util.Locale.ROOT);
        return transactions.execute(status -> {
            jdbc.execute("set local search_path to public");
            Organization organization = organizations.save(new Organization("P41 " + suffix, "P41-" + suffix));
            Company company = companies.save(new Company(organization, "P41 Company", null, null, null, null, null));
            Branch source = branches.save(new Branch(company, "Source", "SRC-" + codeSuffix, "İstanbul", null, null, null));
            Branch destination = branches.save(new Branch(company, "Destination", "DST-" + codeSuffix, "İstanbul", null, null, null));
            Customer customer = customers.save(new Customer(organization, CustomerType.INDIVIDUAL, "P41 Customer",
                    customerNationalId, null, null, null, null, null, null, null));
            Producer producer = producers.save(new Producer(organization, ProducerType.INDIVIDUAL, "P41 Producer",
                    producerNationalId, null, null, null, null, null, null, null));
            Product product = products.save(new Product(organization, "PRD-" + codeSuffix, "P41 Product", null, UnitOfMeasure.KG));
            AppUser user = users.save(new AppUser(organization, "admin-" + suffix, null,
                    "not-a-runtime-credential", "P41", "Tester", Set.of(UserRole.ORG_ADMIN)));
            fixtureOrganizations.add(organization.getId());
            return new Fixture(organization.getId(), source.getId(), destination.getId(), customer.getId(),
                    producer.getId(), product.getId(), user.getId(), user.getUsername(), customerNationalId,
                    producerNationalId, source.getCode(), product.getCode());
        });
    }

    private UUID importOpening(Fixture fixture, ImportType type, String csv) {
        var uploaded = importBatches.upload(type, type.requiresAdoptionDate() ? DATE : null, new MockMultipartFile("file", type.name() + ".csv",
                "text/csv", csv.getBytes(StandardCharsets.UTF_8)));
        assertThat(uploaded.status()).isEqualTo(ImportBatchStatus.READY);
        assertThat(importCoordinator.confirm(uploaded.id()).status()).isEqualTo(ImportBatchStatus.COMPLETED);
        return importBatches.rows(uploaded.id(), 0, 10).content().getFirst().importedEntityId();
    }

    private String inventoryCsv(Fixture fixture, String quantity, String cost, String reason) {
        return "branch_code;product_code;quantity;unit;unit_cost;reason\r\n"
                + fixture.sourceBranchCode() + ";" + fixture.productCode() + ";" + quantity + ";KG;" + cost + ";" + reason + "\r\n";
    }

    private UUID receiveStock(Fixture fixture, String number, String quantity) {
        var created = receipts.create(fixture.sourceBranchId(), new CreateGoodsReceiptRequest(fixture.producerId(), DATE, null,
                List.of(new CreateGoodsReceiptItemRequest(fixture.productId(), new BigDecimal(quantity), UnitOfMeasure.KG,
                        null, null, null, null, BigDecimal.ONE, null)), Set.of()));
        receipts.complete(created.id());
        return jdbc.queryForObject("select id from lots where goods_receipt_id=?", UUID.class, created.id());
    }

    private UUID draftSale(Fixture fixture, String number, String quantity) {
        return sales.create(fixture.sourceBranchId(), new CreateSaleRequest(fixture.customerId(), DATE, null,
                List.of(new CreateSaleItemRequest(fixture.productId(), new BigDecimal(quantity), UnitOfMeasure.KG,
                        BigDecimal.TEN, null)), Set.of())).id();
    }

    private UUID draftTransfer(Fixture fixture, String number, String quantity) {
        return stockTransfers.create(new StockTransferRequest(fixture.sourceBranchId(), fixture.destinationBranchId(), DATE, null,
                List.of(new StockTransferItemRequest(fixture.productId(), new BigDecimal(quantity), UnitOfMeasure.KG, null)))).id();
    }

    private UUID treasuryAccount(String code, UUID branchId) {
        return treasuryAccounts.create(new CreateTreasuryAccountRequest(code + "-" + UUID.randomUUID().toString().substring(0, 6),
                code, TreasuryAccountType.CASH, branchId)).id();
    }

    private List<Outcome> concurrent(Fixture fixture, Operation first, Operation second) throws Exception {
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Outcome> left = executor.submit(() -> inIndependentTransaction(fixture, ready, start, first));
            Future<Outcome> right = executor.submit(() -> inIndependentTransaction(fixture, ready, start, second));
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            return List.of(left.get(20, TimeUnit.SECONDS), right.get(20, TimeUnit.SECONDS));
        } finally {
            start.countDown();
            executor.shutdownNow();
            assertThat(executor.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
        }
    }

    private Outcome inIndependentTransaction(Fixture fixture, CountDownLatch ready, CountDownLatch start,
                                             Operation operation) {
        authenticate(fixture);
        try {
            Object value = transactions.execute(status -> {
                jdbc.execute("set local search_path to public");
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

    private void assertOneSuccessAndOneFailure(List<Outcome> outcomes, Class<? extends Throwable> expectedFailure) {
        assertThat(outcomes).filteredOn(outcome -> outcome.error() == null).hasSize(1);
        assertThat(outcomes).filteredOn(outcome -> outcome.error() != null).singleElement()
                .satisfies(outcome -> assertThat(outcome.error()).isInstanceOf(expectedFailure));
    }

    private void authenticate(Fixture fixture) {
        var principal = new AuthenticatedUserPrincipal(fixture.userId(), fixture.organizationId(),
                fixture.username(), Set.of(UserRole.ORG_ADMIN));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(principal, null,
                List.of(new SimpleGrantedAuthority("ROLE_ORG_ADMIN"))));
    }

    private long count(String sql, Object... parameters) {
        return jdbc.queryForObject(sql, Long.class, parameters);
    }

    private BigDecimal decimal(String sql, Object... parameters) {
        return jdbc.queryForObject(sql, BigDecimal.class, parameters);
    }

    private void deleteFixture(UUID organizationId) {
        transactions.executeWithoutResult(status -> {
            jdbc.execute("set local search_path to public");
            if (count("select count(*) from organizations where id=? and code like 'P41-%'",organizationId) != 1)
                throw new IllegalStateException("Cleanup target is not a P41 test fixture");
            jdbc.execute("alter table treasury_movements disable trigger trg_treasury_movements_append_only");
            jdbc.update("delete from sale_item_lot_allocations where sale_item_id in (select i.id from sale_items i join sales s on s.id=i.sale_id where s.organization_id=?)", organizationId);
            jdbc.update("delete from stock_transfer_allocations where transfer_item_id in (select i.id from stock_transfer_items i join stock_transfers t on t.id=i.transfer_id where t.organization_id=?)", organizationId);
            jdbc.update("delete from inventory_movements where organization_id=?", organizationId);
            jdbc.update("delete from treasury_movements where organization_id=?", organizationId);
            jdbc.update("delete from financial_movements where organization_id=?", organizationId);
            jdbc.update("delete from lots where organization_id=?", organizationId);
            jdbc.update("delete from opening_inventory_records where organization_id=?", organizationId);
            jdbc.update("delete from sale_selected_commercial_rules where sale_id in (select id from sales where organization_id=?)", organizationId);
            jdbc.update("delete from sale_charges where sale_id in (select id from sales where organization_id=?)", organizationId);
            jdbc.update("delete from sale_items where sale_id in (select id from sales where organization_id=?)", organizationId);
            jdbc.update("delete from sales where organization_id=?", organizationId);
            jdbc.update("delete from goods_receipt_selected_commercial_rules where goods_receipt_id in (select id from goods_receipts where organization_id=?)", organizationId);
            jdbc.update("delete from goods_receipt_charges where goods_receipt_id in (select id from goods_receipts where organization_id=?)", organizationId);
            jdbc.update("delete from goods_receipt_items where goods_receipt_id in (select id from goods_receipts where organization_id=?)", organizationId);
            jdbc.update("delete from goods_receipts where organization_id=?", organizationId);
            jdbc.update("delete from stock_transfer_items where transfer_id in (select id from stock_transfers where organization_id=?)", organizationId);
            jdbc.update("delete from stock_transfers where organization_id=?", organizationId);
            jdbc.update("delete from customer_collections where organization_id=?", organizationId);
            jdbc.update("delete from producer_payments where organization_id=?", organizationId);
            jdbc.update("delete from treasury_transfers where organization_id=?", organizationId);
            jdbc.update("delete from treasury_accounts where organization_id=?", organizationId);
            jdbc.update("delete from financial_accounts where organization_id=?", organizationId);
            jdbc.update("delete from import_rows where batch_id in (select id from import_batches where organization_id=?)", organizationId);
            jdbc.update("delete from import_batches where organization_id=?", organizationId);
            jdbc.update("delete from customer_risk_profiles where organization_id=?", organizationId);
            jdbc.update("delete from commercial_charge_definitions where organization_id=?", organizationId);
            jdbc.update("delete from user_branch_access where user_id in (select id from app_users where organization_id=?)", organizationId);
            jdbc.update("delete from user_roles where user_id in (select id from app_users where organization_id=?)", organizationId);
            jdbc.update("delete from app_users where organization_id=?", organizationId);
            jdbc.update("delete from products where organization_id=?", organizationId);
            jdbc.update("delete from customers where organization_id=?", organizationId);
            jdbc.update("delete from producers where organization_id=?", organizationId);
            jdbc.update("delete from branches where company_id in (select id from companies where organization_id=?)", organizationId);
            jdbc.update("delete from companies where organization_id=?", organizationId);
            jdbc.update("delete from organization_subscriptions where organization_id=?", organizationId);
            // Test-only teardown of committed race fixtures, in the same locked transaction.
            // Production cancellation/deletion never deletes these counters. PostgreSQL rolls back DDL on failure.
            jdbc.execute("alter table business_number_sequences disable trigger business_number_counter_guard");
            jdbc.update("delete from business_number_sequences where organization_id=?", organizationId);
            jdbc.execute("alter table business_number_sequences enable trigger business_number_counter_guard");
            jdbc.update("delete from organizations where id=?", organizationId);
            jdbc.execute("alter table treasury_movements enable trigger trg_treasury_movements_append_only");
        });
    }

    @FunctionalInterface
    private interface Operation { Object run(); }
    private record Outcome(Object value, Throwable error) {}
    private record Fixture(UUID organizationId, UUID sourceBranchId, UUID destinationBranchId,
                           UUID customerId, UUID producerId, UUID productId, UUID userId, String username,
                           String customerNationalId, String producerNationalId,
                           String sourceBranchCode, String productCode) {}
}
