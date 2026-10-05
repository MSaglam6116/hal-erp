package com.halerp.backend.einvoice.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.customer.domain.*;
import com.halerp.backend.customer.persistence.CustomerRepository;
import com.halerp.backend.einvoice.application.port.*;
import com.halerp.backend.einvoice.domain.*;
import com.halerp.backend.einvoice.integration.mock.MockEInvoiceAdapter;
import com.halerp.backend.einvoice.integration.security.*;
import com.halerp.backend.einvoice.persistence.*;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.organization.persistence.*;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.product.persistence.ProductRepository;
import com.halerp.backend.sale.domain.*;
import com.halerp.backend.sale.persistence.*;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.shared.security.CurrentUser;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Committed synthetic data, real V61 persistence and explicitly local mock transport only. */
@SpringBootTest(properties={"spring.config.import=", "spring.jpa.open-in-view=false", "halerp.einvoice.provider=mock"})
class InvoiceRemediationPostgresTests {
    @Autowired Environment environment;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager manager;
    @Autowired OrganizationRepository organizations;
    @Autowired CompanyRepository companies;
    @Autowired BranchRepository branches;
    @Autowired CustomerRepository customers;
    @Autowired ProductRepository products;
    @Autowired com.halerp.backend.product.application.ProductService productService;
    @Autowired SaleRepository sales;
    @Autowired SaleItemRepository items;
    @Autowired com.halerp.backend.commercial.persistence.SaleChargeRepository charges;
    @Autowired EInvoiceAccountRepository accounts;
    @Autowired EInvoiceSubmissionRepository submissions;
    @Autowired SaleEInvoiceIssuanceService issuance;
    @Autowired EInvoiceSubmissionService service;
    @Autowired EInvoiceSaleIssuanceReservationService reservations;
    @Autowired SaleInvoicePreviewService preview;
    @Autowired MockEInvoiceAccountSeeder seeder;
    @MockitoBean CurrentUser current;
    @MockitoBean AuditService audit;
    @MockitoBean EInvoiceCredentialVault vault;
    @MockitoSpyBean MockEInvoiceAdapter adapter;
    record Fixture(UUID org, UUID companyA, UUID companyB, UUID saleA, UUID saleB, UUID productA, UUID productB) {}

    @BeforeEach void isolated() {
        assertThat(environment.getProperty("halerp.test-database.isolated",Boolean.class)).isTrue();
        assertThat(environment.getProperty("halerp.einvoice.transport.enabled",Boolean.class)).isFalse();
        assertThat(jdbc.queryForObject("show server_version",String.class)).startsWith("17.");
        when(vault.seal(any())).thenReturn(new EncryptedEInvoiceCredentials(new byte[17],new byte[12],(short)1,1));
        when(vault.open(any())).thenReturn(new EInvoiceCredentials("synthetic", "synthetic"));
    }
    Fixture fixture() {
        Fixture result = new TransactionTemplate(manager).execute(tx -> {
            Organization org=organizations.saveAndFlush(new Organization("Synthetic IA", "IA-"+UUID.randomUUID()));
            Company a=companies.saveAndFlush(new Company(org,"Şirket A",null,"1111111111",null,null,null));
            Company b=companies.saveAndFlush(new Company(org,"Şirket B",null,"3333333333",null,null,null));
            Customer buyer=customers.saveAndFlush(new Customer(org,CustomerType.COMPANY,"Alıcı İğde",null,"2222222222",null,null,null,null,null,null));
            Product p=new Product(org,"A","Elma İğde",(String)null,UnitOfMeasure.KG);p.setDefaultVatRate(new BigDecimal("20.00"));p=products.saveAndFlush(p);
            Product q=new Product(org,"B","Armut",(String)null,UnitOfMeasure.KG);q.setDefaultVatRate(new BigDecimal("1.00"));q=products.saveAndFlush(q);
            Sale saleA=sale(org,a,buyer,p,q); Sale saleB=sale(org,b,buyer,p,q);
            return new Fixture(org.getId(),a.getId(),b.getId(),saleA.getId(),saleB.getId(),p.getId(),q.getId());
        });
        when(current.organizationId()).thenReturn(result.org());
        when(current.organization()).thenReturn(organizations.findById(result.org()).orElseThrow());
        return result;
    }
    Sale sale(Organization org,Company company,Customer customer,Product p,Product q) {
        Branch branch=branches.saveAndFlush(new Branch(company,"Synthetic","IA-"+UUID.randomUUID(),"İstanbul",null,null,null));
        Sale sale=new Sale(org,company,branch,customer,"IA-"+UUID.randomUUID(),LocalDate.of(2026,10,5),null,new BigDecimal("100.50"),new BigDecimal("100.50"));
        sale.complete(BigDecimal.ZERO,new BigDecimal("100.50"));sale=sales.saveAndFlush(sale);
        items.saveAndFlush(new SaleItem(sale,p,new BigDecimal("10.000"),UnitOfMeasure.KG,new BigDecimal("10.0000"),new BigDecimal("100.00"),"Türkçe"));
        items.saveAndFlush(new SaleItem(sale,q,new BigDecimal("1.000"),UnitOfMeasure.KG,new BigDecimal("0.5000"),new BigDecimal("0.50"),null));
        return sale;
    }
    void mutate(Fixture f) {
        jdbc.update("update products set default_vat_rate=10.00,name='Değişti' where id in (?,?)",f.productA(),f.productB());
        jdbc.update("update customers set name='Yeni alıcı' where organization_id=?",f.org());
        jdbc.update("update companies set name='Yeni şirket' where id=?",f.companyA());
    }
    @Test void startupValidatesFreshV61Schema() {
        assertThat(jdbc.queryForObject("select max(version::integer) from flyway_schema_history where success",Integer.class)).isEqualTo(61);
        assertThat(environment.getProperty("spring.jpa.hibernate.ddl-auto")).isEqualTo("validate");
    }
    @Test void acceptedMixedVatDocumentSurvivesMasterEditsAndNewPersistenceReads() {
        Fixture f=fixture();var sent=issuance.issue(f.saleA(),null);
        assertThat(sent.status()).isEqualTo(EInvoiceSubmissionStatus.PROCESSING);
        assertThat(submissions.findById(sent.id()).orElseThrow().getIssuedPreview()).isNull();
        service.refreshStatus(sent.id());
        var before=preview.preview(f.saleA());
        assertThat(before.totals().lineExtensionAmount()).isEqualByComparingTo("100.50");
        assertThat(before.totals().taxTotal()).isEqualByComparingTo("20.01");
        assertThat(before.totals().payableAmount()).isEqualByComparingTo("120.51");
        assertThat(before.taxBreakdown()).hasSize(2);
        assertThat(before.amountInWords()).isEqualTo(TurkishMoneyWords.toWords(new BigDecimal("120.51")));
        assertThat(before.lines()).extracting(line -> line.vatRate().stripTrailingZeros()).containsExactlyInAnyOrder(new BigDecimal("2E+1"),BigDecimal.ONE);
        String stored=jdbc.queryForObject("select issued_preview::text from einvoice_submissions where id=?",String.class,sent.id());
        mutate(f);
        // Each repository/service read has a new transaction; no first-level cache or OSIV.
        assertThat(preview.preview(f.saleA())).isEqualTo(before);
        assertThat(submissions.findById(sent.id()).orElseThrow().getIssuedPreview()).isEqualTo(before);
        // A recreated reader with another selected provider still returns the persisted historical provenance.
        var recreated=new SaleInvoicePreviewService(sales,items,charges,products,submissions,current,"izibiz");
        assertThat(recreated.preview(f.saleA())).isEqualTo(before);
        assertThat(jdbc.queryForObject("select issued_preview::text from einvoice_submissions where id=?",String.class,sent.id())).isEqualTo(stored);
        assertThatThrownBy(()->issuance.issue(f.saleA(),null)).isInstanceOf(EInvoiceConfigurationConflictException.class);
        assertThat(jdbc.queryForObject("select count(*) from einvoice_submissions where sale_id=?",Integer.class,f.saleA())).isEqualTo(1);
        verify(adapter,times(1)).sendInvoice(any(),any());
    }
    @Test void productVatServiceRoundTripIsUsedBySubsequentInvoiceAndRemainsHistorical() {
        Fixture f=fixture();
        var created=productService.create(f.org(),new com.halerp.backend.product.api.dto.CreateProductRequest(
                "VAT-"+UUID.randomUUID(),"İğde",null,null,null,UnitOfMeasure.KG,new BigDecimal("4.50")));
        assertThat(productService.findById(created.id()).defaultVatRate()).isEqualByComparingTo("4.50");
        var defaults=productService.create(f.org(),new com.halerp.backend.product.api.dto.CreateProductRequest(
                "DEFAULT-"+UUID.randomUUID(),"Default",null,UnitOfMeasure.KG));
        assertThat(defaults.defaultVatRate()).isEqualByComparingTo("20.00");
        UUID saleId=new TransactionTemplate(manager).execute(tx -> sale(current.organization(),
                companies.findById(f.companyA()).orElseThrow(),customers.findAllByOrganizationIdOrderByNameAsc(f.org()).getFirst(),
                products.findById(created.id()).orElseThrow(),products.findById(f.productB()).orElseThrow()).getId());
        var sent=issuance.issue(saleId,null);service.refreshStatus(sent.id());
        var historical=preview.preview(saleId);
        assertThat(historical.totals().taxTotal()).isEqualByComparingTo("4.51");
        assertThat(historical.totals().payableAmount()).isEqualByComparingTo("105.01");
        var updated=productService.update(created.id(),new com.halerp.backend.product.api.dto.UpdateProductRequest(
                "İğde updated",null,null,null,UnitOfMeasure.KG,new BigDecimal("100.00")));
        assertThat(updated.defaultVatRate()).isEqualByComparingTo("100.00");
        assertThat(productService.findById(created.id()).defaultVatRate()).isEqualByComparingTo("100.00");
        assertThat(preview.preview(saleId)).isEqualTo(historical);
    }
    @Test void cancelledArchiveRetainsItsAcceptedSnapshot() {
        Fixture f=fixture();
        doReturn(new EInvoiceProviderPort.TaxpayerLookup(false,null,null)).when(adapter).checkUser(any(),any());
        var sent=issuance.issue(f.saleA(),null);
        assertThat(sent.documentType()).isEqualTo(EInvoiceDocumentType.EARSIV);
        service.refreshStatus(sent.id());var before=preview.preview(f.saleA());
        assertThat(service.cancelArchiveInvoice(sent.id(),"Synthetic cancellation").status()).isEqualTo(EInvoiceSubmissionStatus.CANCELLED);
        mutate(f);
        assertThat(preview.preview(f.saleA())).isEqualTo(before);
        assertThat(submissions.findById(sent.id()).orElseThrow().getIssuedPreview()).isEqualTo(before);
    }
    @Test void uncertainOutcomeKeepsOwnedIntentAndPromotesItWithoutAnotherSend() {
        Fixture f=fixture();
        doThrow(new EInvoiceProviderException(EInvoiceProviderException.FailureCategory.HTTP_ERROR,"Synthetic uncertainty")).when(adapter).sendInvoice(any(),any());
        var sent=issuance.issue(f.saleA(),null);
        assertThat(sent.status()).isEqualTo(EInvoiceSubmissionStatus.RETRY_WAIT);
        var pending=submissions.findById(sent.id()).orElseThrow();
        assertThat(pending.getIssuedPreview()).isNull();
        var intent=pending.getPreviewIntent(); assertThat(intent).isNotNull();
        mutate(f);
        assertThatThrownBy(()->issuance.issue(f.saleA(),null)).isInstanceOf(EInvoiceConfigurationConflictException.class);
        service.refreshStatus(sent.id());
        assertThat(preview.preview(f.saleA())).isEqualTo(intent);
        verify(adapter,times(1)).sendInvoice(any(),any());
    }
    @Test void definitiveFailureHasNoIssuedSnapshot() {
        Fixture f=fixture();var sent=issuance.issue(f.saleA(),null);
        doReturn(new EInvoiceProviderPort.InvoiceStatus(sent.invoiceNumber(),sent.invoiceUuid(),"FAILED","Synthetic","1110","Rejected","OUT"))
                .when(adapter).getInvoiceStatus(any(),any(),any());
        service.refreshStatus(sent.id());
        var failed=submissions.findById(sent.id()).orElseThrow();
        assertThat(failed.getStatus()).isEqualTo(EInvoiceSubmissionStatus.FAILED);
        assertThat(failed.getIssuedPreview()).isNull();assertThat(failed.getPreviewIntent()).isNull();
        assertThatThrownBy(()->preview.preview(f.saleA())).isInstanceOf(EInvoiceConfigurationConflictException.class);
    }
    @Test void legacyAcceptedHistoryIsExplicitlyUnavailableWithoutBackfill() {
        Fixture f=fixture();var account=seeder.ensureAccountFor(current.organization(),"1111111111");
        EInvoiceSubmission legacy=new EInvoiceSubmission(current.organization(),account,EInvoiceDocumentType.EFATURA,f.saleA(),
                "EFT2026000000001",UUID.randomUUID().toString(),"2222222222","urn:mail:legacy");
        legacy.recordSendAttempt(true,Instant.now(),null,null,null);legacy.recordStatus(Instant.now(),"1300","Synthetic",null);
        UUID id=submissions.saveAndFlush(legacy).getId();mutate(f);
        assertThatThrownBy(()->preview.preview(f.saleA())).isInstanceOf(EInvoiceConfigurationConflictException.class).hasMessageContaining("tarihsel");
        assertThat(jdbc.queryForObject("select issued_preview is null and preview_intent is null and preview_version is null from einvoice_submissions where id=?",Boolean.class,id)).isTrue();
        verify(adapter,never()).sendInvoice(any(),any());
    }
    @Test void companyARejectsBAccountThenBothCompaniesIssueWithTheirOwnSenders() {
        Fixture f=fixture();var b=seeder.ensureAccountFor(current.organization(),"3333333333");
        var reservation=reservations.reserve(f.saleA());
        byte[] wrong=EInvoiceTestDocumentFactory.invoice("EFT2026000000001",UUID.randomUUID().toString(),"TEMELFATURA","3333333333","2222222222","urn:mail:receiver");
        assertThatThrownBy(()->service.issueReserved(b,EInvoiceDocumentType.EFATURA,f.saleA(),reservation.token(),"2222222222","urn:mail:receiver",wrong))
                .isInstanceOf(EInvoiceInvalidRequestException.class);
        assertThat(jdbc.queryForObject("select count(*) from einvoice_submissions where sale_id=?",Integer.class,f.saleA())).isZero();
        assertThat(jdbc.queryForObject("select count(*) from einvoice_sale_issuance_reservations where sale_id=?",Integer.class,f.saleA())).isZero();
        verify(adapter,never()).sendInvoice(any(),any());
        var aIssued=issuance.issue(f.saleA(),null);var bIssued=issuance.issue(f.saleB(),null);
        assertThat(jdbc.queryForObject("select a.sender_vkn from einvoice_accounts a join einvoice_submissions s on s.account_id=a.id where s.id=?",String.class,aIssued.id())).isEqualTo("1111111111");
        assertThat(jdbc.queryForObject("select a.sender_vkn from einvoice_accounts a join einvoice_submissions s on s.account_id=a.id where s.id=?",String.class,bIssued.id())).isEqualTo("3333333333");
        service.refreshStatus(aIssued.id());service.refreshStatus(bIssued.id());
        assertThat(preview.preview(f.saleA()).seller().taxNumber()).isEqualTo("1111111111");
        assertThat(preview.preview(f.saleB()).seller().taxNumber()).isEqualTo("3333333333");
        when(current.organizationId()).thenReturn(UUID.randomUUID());
        assertThatThrownBy(()->preview.preview(f.saleA())).isInstanceOf(EInvoiceResourceNotFoundException.class);
    }
    @Test void ambiguousCompanyTaxIdentityFailsBeforeDispatch() {
        Fixture f=fixture();companies.saveAndFlush(new Company(current.organization(),"Collision",null,"1111111111",null,null,null));
        assertThatThrownBy(()->issuance.issue(f.saleA(),null)).isInstanceOf(EInvoiceInvalidRequestException.class);
        verify(adapter,never()).sendInvoice(any(),any());
        assertThat(jdbc.queryForObject("select count(*) from einvoice_submissions where sale_id=?",Integer.class,f.saleA())).isZero();
    }
    @Test void historicalSenderDriftCannotUseCompanyBIdentityForCompanyAProviderOperations() {
        Fixture f=fixture();var sent=issuance.issue(f.saleA(),null);service.refreshStatus(sent.id());
        var historical=preview.preview(f.saleA());clearInvocations(adapter);
        jdbc.update("update einvoice_accounts set sender_vkn='3333333333' where id=?",sent.accountId());
        assertThatThrownBy(()->service.refreshStatus(sent.id())).isInstanceOf(EInvoiceInvalidRequestException.class);
        assertThatThrownBy(()->service.fetchInvoice(sent.id())).isInstanceOf(EInvoiceInvalidRequestException.class);
        assertThat(preview.preview(f.saleA())).isEqualTo(historical);
        assertThat(historical.seller().taxNumber()).isEqualTo("1111111111");
        verifyNoInteractions(adapter);
    }
    @Test void databaseRejectsIssuedHistoryRewritesAndMissingOrUnownedPromotion() {
        Fixture f=fixture();var sent=issuance.issue(f.saleA(),null);
        assertThatThrownBy(()->jdbc.update("update einvoice_submissions set status='SUCCESS' where id=?",sent.id())).isInstanceOf(org.springframework.dao.DataAccessException.class);
        assertThatThrownBy(()->jdbc.update("update einvoice_submissions set preview_intent='{}'::jsonb where id=?",sent.id())).isInstanceOf(org.springframework.dao.DataAccessException.class);
        service.refreshStatus(sent.id());var before=preview.preview(f.saleA());
        assertThatThrownBy(()->jdbc.update("update einvoice_submissions set issued_preview=jsonb_set(issued_preview,'{totals,payableAmount}','999') where id=?",sent.id())).isInstanceOf(org.springframework.dao.DataAccessException.class);
        assertThatThrownBy(()->jdbc.update("delete from einvoice_submissions where id=?",sent.id())).isInstanceOf(org.springframework.dao.DataAccessException.class);
        assertThat(preview.preview(f.saleA())).isEqualTo(before);
    }
    @Test void businessTimeUsesIstanbulAndLeavesStoredInstantIntact() {
        Fixture f=fixture();Instant instant=Instant.parse("2026-10-04T22:30:00Z");
        jdbc.update("update sales set created_at=? where id=?",java.sql.Timestamp.from(instant),f.saleA());
        TimeZone previous=TimeZone.getDefault();
        try {TimeZone.setDefault(TimeZone.getTimeZone("UTC"));assertThat(preview.preview(f.saleA()).issueTime()).isEqualTo(LocalTime.of(1,30));}
        finally {TimeZone.setDefault(previous);}
        assertThat(jdbc.queryForObject("select created_at from sales where id=?",java.sql.Timestamp.class,f.saleA()).toInstant()).isEqualTo(instant);
    }
    @Test void concurrentMockSeedingCreatesOneAccountPerSender() throws Exception {
        Fixture f=fixture();Organization org=current.organization();var barrier=new CyclicBarrier(2);
        try(var workers=Executors.newFixedThreadPool(2)) {
            Callable<UUID> task=()->{barrier.await(10,TimeUnit.SECONDS);return seeder.ensureAccountFor(org,"1111111111").getId();};
            var a=workers.submit(task);var b=workers.submit(task);
            assertThat(a.get(20,TimeUnit.SECONDS)).isEqualTo(b.get(20,TimeUnit.SECONDS));
        }
        assertThat(jdbc.queryForObject("select count(*) from einvoice_accounts where organization_id=? and sender_vkn=?",Integer.class,f.org(),"1111111111")).isEqualTo(1);
    }
}
