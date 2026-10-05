package com.halerp.backend.einvoice.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.customer.domain.*;
import com.halerp.backend.customer.persistence.CustomerRepository;
import com.halerp.backend.einvoice.application.port.*;
import com.halerp.backend.einvoice.domain.*;
import com.halerp.backend.einvoice.integration.security.*;
import com.halerp.backend.einvoice.persistence.*;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.organization.persistence.*;
import com.halerp.backend.sale.domain.Sale;
import com.halerp.backend.sale.persistence.SaleRepository;
import com.halerp.backend.shared.security.CurrentUser;
import jakarta.persistence.EntityManager;
import org.hibernate.LazyInitializationException;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Fixtures commit and clear before orchestration; there is no ambient test transaction or OSIV. */
@SpringBootTest(properties={"spring.config.import=", "spring.jpa.open-in-view=false"})
class EInvoiceDetachedEntryPointsPostgresTests {
    @Autowired Environment environment;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager entityManager;
    @Autowired PlatformTransactionManager manager;
    @Autowired OrganizationRepository organizations;
    @Autowired CompanyRepository companies;
    @Autowired BranchRepository branches;
    @Autowired CustomerRepository customers;
    @Autowired SaleRepository sales;
    @Autowired EInvoiceAccountRepository accounts;
    @Autowired EInvoiceSubmissionRepository submissions;
    @Autowired SaleEInvoiceIssuanceService issuance;
    @Autowired EInvoiceSubmissionService service;
    @Autowired SaleInvoicePreviewService preview;
    @Autowired com.halerp.backend.product.persistence.ProductRepository products;
    @Autowired com.halerp.backend.sale.persistence.SaleItemRepository items;
    @MockitoBean CurrentUser current;
    @MockitoBean AuditService audit;
    @MockitoBean EInvoiceCredentialVault vault;
    @MockitoBean EInvoiceProviderPort provider;
    TransactionTemplate transactions;
    record Fixture(UUID org, UUID sale, UUID account, UUID invoice, UUID archive) {}

    @BeforeEach void isolated() {
        assertThat(environment.getProperty("halerp.test-database.isolated",Boolean.class)).isTrue();
        assertThat(environment.getProperty("spring.jpa.open-in-view",Boolean.class)).isFalse();
        assertThat(jdbc.queryForObject("select current_database()",String.class)).isEqualTo("halerp_test");
        transactions = new TransactionTemplate(manager);
        when(vault.open(any())).thenReturn(new EInvoiceCredentials("synthetic-user","synthetic-password"));
    }
    Fixture fixture(boolean identity) {
        Fixture fixture=transactions.execute(status->{
            String suffix=UUID.randomUUID().toString();
            Organization org=organizations.saveAndFlush(new Organization("Synthetic detached fixture","DET-"+suffix));
            Company company=companies.saveAndFlush(new Company(org,"Synthetic company",null,"1111111111",null,null,null));
            Branch branch=branches.saveAndFlush(new Branch(company,"Synthetic branch","MAIN","Synthetic city",null,null,null));
            Customer customer=customers.saveAndFlush(new Customer(org,CustomerType.COMPANY,"Synthetic customer",null,
                    identity?"2222222222":null,null,null,null,null,null,null));
            Sale sale=new Sale(org,company,branch,customer,"DET-"+suffix,LocalDate.of(2026,10,2),null,new BigDecimal("100.00"),new BigDecimal("100.00"));
            sale.complete(BigDecimal.ZERO,new BigDecimal("100.00"));sale=sales.saveAndFlush(sale);
            EInvoiceAccount account=new EInvoiceAccount(org,"Synthetic account","test","1111111111","urn:mail:synthetic-sender",
                    new EncryptedEInvoiceCredentials(new byte[17],new byte[12],(short)1,1),Instant.now());
            account.setEnabled(true);account=accounts.saveAndFlush(account);
            EInvoiceSubmission invoice=new EInvoiceSubmission(org,account,EInvoiceDocumentType.EFATURA,null,
                    "EFT2026000000001",UUID.randomUUID().toString(),"2222222222","urn:mail:synthetic-receiver");
            invoice.recordSendAttempt(true,Instant.now(),null,null,null);invoice=submissions.saveAndFlush(invoice);
            EInvoiceSubmission archive=new EInvoiceSubmission(org,account,EInvoiceDocumentType.EARSIV,null,
                    "EAR2026000000001",UUID.randomUUID().toString(),"2222222222",null);
            archive.recordSendAttempt(true,Instant.now(),null,null,"synthetic-web-key");archive=submissions.saveAndFlush(archive);
            Fixture result=new Fixture(org.getId(),sale.getId(),account.getId(),invoice.getId(),archive.getId());
            entityManager.flush();entityManager.clear();return result;
        });
        when(current.organizationId()).thenReturn(fixture.org());
        when(current.organization()).thenReturn(organizations.findById(fixture.org()).orElseThrow());
        assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
        return fixture;
    }
    void outsideTransaction(EInvoiceProviderAuthentication authentication, Fixture fixture) {
        assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
        assertThat(authentication.organizationId()).isEqualTo(fixture.org());
        assertThat(authentication.accountId()).isEqualTo(fixture.account());
        assertThat(authentication.credentialVersion()).isEqualTo(1);
    }
    @Test void unfetchedControlReallyIsDetachedAfterCommittedFixtures() {
        Fixture f=fixture(true);
        Sale detached=sales.findById(f.sale()).orElseThrow();
        assertThatThrownBy(()->detached.getCustomer().getTaxNumber()).isInstanceOf(LazyInitializationException.class);
        EInvoiceSubmission submission=submissions.findById(f.invoice()).orElseThrow();
        assertThatThrownBy(()->submission.getAccount().encryptedCredentials()).isInstanceOf(LazyInitializationException.class);
        verifyNoInteractions(provider);
    }
    @Test void decideMaterializesCustomerAndReachesProviderWithoutTransaction() {
        Fixture f=fixture(true);
        when(provider.checkUser(any(),eq("2222222222"))).thenAnswer(call->{outsideTransaction(call.getArgument(0),f);
            return new EInvoiceProviderPort.TaxpayerLookup(true,"urn:mail:synthetic-receiver","Synthetic title");});
        var result=issuance.decide(f.sale());
        assertThat(result.documentType()).isEqualTo(EInvoiceDocumentType.EFATURA);
        assertThat(result.customerVkn()).isEqualTo("2222222222");
        transactions.executeWithoutResult(status->entityManager.clear());
        assertThat(issuance.decide(f.sale()).customerVkn()).isEqualTo("2222222222");
        verify(provider,times(1)).checkUser(any(),eq("2222222222"));verifyNoMoreInteractions(provider);
    }
    @Test void refreshStatusMaterializesAccountAndCommitsProviderStatus() {
        Fixture f=fixture(true);
        EInvoiceSubmission initial=submissions.findById(f.invoice()).orElseThrow();
        when(provider.getInvoiceStatus(any(),eq(initial.getInvoiceNumber()),eq(initial.getInvoiceUuid())))
                .thenAnswer(call->{outsideTransaction(call.getArgument(0),f);return new EInvoiceProviderPort.InvoiceStatus(
                        initial.getInvoiceNumber(),initial.getInvoiceUuid(),"SUCCESS","Synthetic","1300","Synthetic success","OUT");});
        assertThat(service.refreshStatus(f.invoice()).status()).isEqualTo(EInvoiceSubmissionStatus.SUCCESS);
        assertThat(jdbc.queryForObject("select gib_status_code from einvoice_submissions where id=?",String.class,f.invoice())).isEqualTo("1300");
        verify(provider,times(1)).getInvoiceStatus(any(),eq(initial.getInvoiceNumber()),eq(initial.getInvoiceUuid()));verifyNoMoreInteractions(provider);
    }
    @Test void fetchInvoiceMaterializesAccountAndReturnsExactlyProviderRecords() {
        Fixture f=fixture(true);EInvoiceSubmission initial=submissions.findById(f.invoice()).orElseThrow();
        var records=List.of(new EInvoiceProviderPort.InvoiceRecord(initial.getInvoiceNumber(),initial.getInvoiceUuid(),
                "SUCCESS","Synthetic","1300","Synthetic success","eA=="));
        when(provider.getInvoice(any(),eq(initial.getInvoiceNumber()),eq(initial.getInvoiceUuid())))
                .thenAnswer(call->{outsideTransaction(call.getArgument(0),f);return records;});
        assertThat(service.fetchInvoice(f.invoice())).isEqualTo(records);
        verify(provider,times(1)).getInvoice(any(),eq(initial.getInvoiceNumber()),eq(initial.getInvoiceUuid()));verifyNoMoreInteractions(provider);
    }
    @Test void archiveRefreshAlsoMaterializesAccountWithoutChangingLifecycle() {
        Fixture f=fixture(true);EInvoiceSubmission initial=submissions.findById(f.archive()).orElseThrow();
        when(provider.getArchiveInvoiceStatus(any(),eq(initial.getInvoiceNumber()),eq(initial.getInvoiceUuid())))
                .thenAnswer(call->{outsideTransaction(call.getArgument(0),f);return new EInvoiceProviderPort.ArchiveStatus(
                        initial.getInvoiceNumber(),initial.getInvoiceUuid(),"SUCCESS","Synthetic",null,null,"new-synthetic-key");});
        assertThat(service.refreshStatus(f.archive()).webKey()).isEqualTo("new-synthetic-key");
        assertThat(submissions.findById(f.archive()).orElseThrow().getStatus()).isEqualTo(EInvoiceSubmissionStatus.SUCCESS);
        verify(provider,times(1)).getArchiveInvoiceStatus(any(),eq(initial.getInvoiceNumber()),eq(initial.getInvoiceUuid()));verifyNoMoreInteractions(provider);
    }
    @Test void everyEntryPointRejectsOtherOrganizationBeforeProvider() {
        Fixture f=fixture(true);when(current.organizationId()).thenReturn(UUID.randomUUID());
        assertThatThrownBy(()->issuance.decide(f.sale())).isInstanceOf(EInvoiceResourceNotFoundException.class);
        assertThatThrownBy(()->service.refreshStatus(f.invoice())).isInstanceOf(EInvoiceResourceNotFoundException.class);
        assertThatThrownBy(()->service.fetchInvoice(f.invoice())).isInstanceOf(EInvoiceResourceNotFoundException.class);
        verifyNoInteractions(provider,vault);
    }
    @Test void localIdentityAndDocumentTypeFailuresNeverReachProvider() {
        Fixture f=fixture(false);
        assertThatThrownBy(()->issuance.decide(f.sale())).isInstanceOf(EInvoiceInvalidRequestException.class);
        assertThatThrownBy(()->service.fetchInvoice(f.archive())).isInstanceOf(EInvoiceInvalidRequestException.class);
        assertThatThrownBy(()->service.refreshStatus(UUID.randomUUID())).isInstanceOf(EInvoiceResourceNotFoundException.class);
        verifyNoInteractions(provider,vault);
    }
    @Test void saleIssuanceReservationAndBindingRemainIntact() {
        Fixture f=fixture(true);
        when(provider.checkUser(any(),eq("2222222222"))).thenAnswer(call->{outsideTransaction(call.getArgument(0),f);
            return new EInvoiceProviderPort.TaxpayerLookup(true,"urn:mail:synthetic-receiver","Synthetic");});
        doAnswer(call->{outsideTransaction(call.getArgument(0),f);return null;}).when(provider).sendInvoice(any(),any());
        byte[] xml=EInvoiceTestDocumentFactory.invoice("EFT2026000000002",UUID.randomUUID().toString(),"TEMELFATURA",
                "1111111111","2222222222","urn:mail:synthetic-receiver");
        var result=issuance.issue(f.sale(),Base64.getEncoder().encodeToString(xml));
        assertThat(result.saleId()).isEqualTo(f.sale());assertThat(result.accountId()).isEqualTo(f.account());
        assertThat(result.status()).isEqualTo(EInvoiceSubmissionStatus.PROCESSING);
        verify(provider,times(1)).checkUser(any(),eq("2222222222"));verify(provider,times(1)).sendInvoice(any(),any());verifyNoMoreInteractions(provider);
    }
    @Test void cancellationClaimAlreadyMaterializesItsAccountAndStillWorks() {
        Fixture f=fixture(true);
        doAnswer(call->{outsideTransaction(call.getArgument(0),f);return null;}).when(provider).cancelArchiveInvoice(any(),anyString(),anyString(),anyString());
        assertThat(service.cancelArchiveInvoice(f.archive(),"Synthetic cancellation").status()).isEqualTo(EInvoiceSubmissionStatus.CANCELLED);
        assertThat(submissions.findById(f.archive()).orElseThrow().getCancellationToken()).isNull();
        verify(provider,times(1)).cancelArchiveInvoice(any(),anyString(),anyString(),eq("Synthetic cancellation"));verifyNoMoreInteractions(provider);
    }
    @Test void realProviderDoublePersistsUblVatRatherThanProductDefaultsAcrossReload() {
        Fixture f=fixture(true);
        UUID productId=transactions.execute(tx -> {
            var product=new com.halerp.backend.product.domain.Product(current.organization(),"UBL","İğde",
                    (String)null,com.halerp.backend.shared.domain.UnitOfMeasure.KG);
            product.setDefaultVatRate(new BigDecimal("1.00"));product=products.saveAndFlush(product);
            items.saveAndFlush(new com.halerp.backend.sale.domain.SaleItem(sales.findById(f.sale()).orElseThrow(),product,
                    new BigDecimal("10.000"),com.halerp.backend.shared.domain.UnitOfMeasure.KG,
                    new BigDecimal("10.0000"),new BigDecimal("100.00"),null));
            return product.getId();
        });
        when(provider.checkUser(any(),any())).thenAnswer(call -> {
            outsideTransaction(call.getArgument(0),f);
            return new EInvoiceProviderPort.TaxpayerLookup(true,"urn:mail:synthetic-receiver","Synthetic");
        });
        doAnswer(call -> {outsideTransaction(call.getArgument(0),f);return null;}).when(provider).sendInvoice(any(),any());
        String uuid=UUID.randomUUID().toString();String number="EFT2026000000002";
        var sent=issuance.issue(f.sale(),Base64.getEncoder().encodeToString(EInvoiceTestDocumentFactory.invoice(
                number,uuid,"TEMELFATURA","1111111111","2222222222","urn:mail:synthetic-receiver")));
        when(provider.getInvoiceStatus(any(),eq(number),eq(uuid))).thenAnswer(call -> {
            outsideTransaction(call.getArgument(0),f);
            return new EInvoiceProviderPort.InvoiceStatus(number,uuid,"SUCCESS","Synthetic","1300","Synthetic","OUT");
        });
        service.refreshStatus(sent.id());var historical=preview.preview(f.sale());
        assertThat(historical.totals().payableAmount()).isEqualByComparingTo("120.00");
        assertThat(historical.lines().getFirst().vatRate()).isEqualByComparingTo("20.00");
        jdbc.update("update products set default_vat_rate=99.00,name='Changed' where id=?",productId);
        assertThat(preview.preview(f.sale())).isEqualTo(historical);
        assertThat(submissions.findById(sent.id()).orElseThrow().getIssuedPreview()).isEqualTo(historical);
        verify(provider,times(1)).sendInvoice(any(),any());
    }
}
