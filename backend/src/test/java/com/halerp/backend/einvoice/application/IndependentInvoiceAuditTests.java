package com.halerp.backend.einvoice.application;

import com.halerp.backend.customer.domain.Customer;
import com.halerp.backend.einvoice.application.port.EInvoiceProviderPort;
import com.halerp.backend.einvoice.domain.*;
import com.halerp.backend.einvoice.integration.mock.MockEInvoiceAdapter;
import com.halerp.backend.einvoice.integration.security.EInvoiceCredentialVault;
import com.halerp.backend.einvoice.persistence.*;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.product.persistence.ProductRepository;
import com.halerp.backend.sale.domain.*;
import com.halerp.backend.sale.persistence.*;
import com.halerp.backend.commercial.persistence.SaleChargeRepository;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.shared.security.CurrentUser;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Independent audit contracts retained after remediation; no live transport or database. */
class IndependentInvoiceAuditTests {
    final UUID organizationId = UUID.randomUUID(), saleId = UUID.randomUUID(), productId = UUID.randomUUID();
    final SaleRepository sales = mock(SaleRepository.class);
    final SaleItemRepository items = mock(SaleItemRepository.class);
    final SaleChargeRepository charges = mock(SaleChargeRepository.class);
    final ProductRepository products = mock(ProductRepository.class);
    final EInvoiceSubmissionRepository submissions = mock(EInvoiceSubmissionRepository.class);
    final CurrentUser current = mock(CurrentUser.class);
    final Organization organization = mock(Organization.class);
    final Sale sale = mock(Sale.class);
    final Product product = new Product(organization, "SYNTHETIC", "Synthetic product", (String)null, UnitOfMeasure.KG);
    final SaleInvoicePreviewService preview = new SaleInvoicePreviewService(sales, items, charges, products, submissions, current, "mock");

    void fixture(boolean issued) {
        when(organization.getId()).thenReturn(organizationId);
        when(current.organizationId()).thenReturn(organizationId);
        when(sales.findById(saleId)).thenReturn(Optional.of(sale));
        when(sale.getOrganization()).thenReturn(organization);
        when(sale.getId()).thenReturn(saleId);
        when(sale.getSaleDate()).thenReturn(LocalDate.of(2026,10,5));
        when(sale.getCreatedAt()).thenReturn(Instant.parse("2026-10-04T22:30:00Z"));
        Company company = mock(Company.class); Branch branch = mock(Branch.class); Customer customer = mock(Customer.class);
        when(company.getName()).thenReturn("Synthetic company"); when(customer.getName()).thenReturn("Synthetic buyer");
        when(customer.getTaxNumber()).thenReturn("2222222222");
        when(sale.getCompany()).thenReturn(company); when(sale.getBranch()).thenReturn(branch); when(sale.getCustomer()).thenReturn(customer);
        ReflectionTestUtils.setField(product,"id",productId);
        product.setDefaultVatRate(new BigDecimal("20.00"));
        when(items.findAllBySaleIdOrderById(saleId)).thenReturn(List.of(new SaleItem(sale,product,new BigDecimal("10.000"),UnitOfMeasure.KG,new BigDecimal("10.0000"),new BigDecimal("100.00"),null)));
        when(products.findAllById(any())).thenReturn(List.of(product));
        when(charges.findAllBySaleIdInOrderByCreatedAtAscIdAsc(List.of(saleId))).thenReturn(List.of());
        EInvoiceSubmission submission = new EInvoiceSubmission(organization,mock(EInvoiceAccount.class),EInvoiceDocumentType.EFATURA,saleId,"EFT2026000000001",UUID.randomUUID().toString(),"2222222222","urn:mail:synthetic");
        if (issued) {
            // V61 captures history during the owned pending transaction, before provider dispatch.
            submission.capturePreviewIntent(preview.capture(sale, submission.getDocumentType(),
                    submission.getInvoiceNumber(), submission.getInvoiceUuid()));
            submission.recordSendAttempt(true,Instant.parse("2026-10-05T08:00:00Z"),null,null,null);
            submission.recordStatus(Instant.parse("2026-10-05T08:01:00Z"),"1300","Synthetic accepted",null);
            assertThat(submission.getStatus()).isEqualTo(EInvoiceSubmissionStatus.SUCCESS);
        }
        when(submissions.findFirstByOrganizationIdAndSaleIdOrderByCreatedAtDesc(organizationId,saleId)).thenReturn(issued?Optional.of(submission):Optional.empty());
    }

    @Test void issuedInvoiceFinancialContentMustSurviveProductVatChanges() {
        fixture(true);
        var before=preview.preview(saleId);
        assertThat(before.totals().payableAmount()).isEqualByComparingTo("120.00");
        product.setDefaultVatRate(new BigDecimal("1.00"));
        var after=preview.preview(saleId);
        assertThat(after.invoiceNumber()).isEqualTo(before.invoiceNumber());
        assertThat(after.ettn()).isEqualTo(before.ettn());
        assertThat(after.totals().payableAmount()).as("Same issued document must not change from 120 to 101 after a product edit").isEqualByComparingTo(before.totals().payableAmount());
    }

    @Test void invoiceTimeMustUseIstanbulOnAUtcServer() {
        fixture(false); TimeZone previous=TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
            assertThat(preview.preview(saleId).issueTime()).isEqualTo(LocalTime.of(1,30));
        } finally {TimeZone.setDefault(previous);}
    }

    @Test void realProviderMustRefreshSyntheticMockTaxpayerEvidence() {
        var repository=mock(EInvoiceTaxpayerCheckRepository.class);
        var realProvider=mock(EInvoiceProviderPort.class);
        var vault=mock(EInvoiceCredentialVault.class);
        String vkn="2222222222";
        var mockLookup=new MockEInvoiceAdapter().checkUser(null,vkn);
        var cached=new EInvoiceTaxpayerCheck(organization,vkn,mockLookup.registered(),mockLookup.alias(),mockLookup.title(),Instant.now());
        when(current.organizationId()).thenReturn(organizationId);
        when(repository.findByOrganizationIdAndVkn(organizationId,vkn)).thenReturn(Optional.of(cached));
        when(current.organization()).thenReturn(organization);
        when(organization.getId()).thenReturn(organizationId);
        var account=mock(EInvoiceAccount.class);
        when(account.getOrganization()).thenReturn(organization);
        when(account.getId()).thenReturn(UUID.randomUUID());
        when(account.isEnabled()).thenReturn(true);
        when(account.getCredentialVersion()).thenReturn(1L);
        when(vault.open(any())).thenReturn(new com.halerp.backend.einvoice.integration.security.EInvoiceCredentials("synthetic", "synthetic"));
        when(realProvider.checkUser(any(),eq(vkn))).thenReturn(new EInvoiceProviderPort.TaxpayerLookup(true,"urn:mail:real-test-double","Synthetic"));
        var service=new EInvoiceTaxpayerService(vault,realProvider,current);
        var actual=service.check(account,vkn);
        assertThat(actual.getGibAlias()).as("Real-provider decision must not reuse a demo GIB alias").doesNotContain("mock-");
        verify(realProvider).checkUser(any(),eq(vkn));
        verifyNoInteractions(repository);
    }

    @Test void previewRejectsForeignOrganizationBeforeLoadingLines() {
        fixture(false); when(current.organizationId()).thenReturn(UUID.randomUUID());
        assertThatThrownBy(()->preview.preview(saleId)).isInstanceOf(EInvoiceResourceNotFoundException.class);
        verifyNoInteractions(items,products,charges,submissions);
    }

    @Test void onePercentVatAndSmallMoneyWordsUseDecimalArithmetic() {
        fixture(false); product.setDefaultVatRate(new BigDecimal("1.00"));
        var result=preview.preview(saleId);
        assertThat(result.totals().taxTotal()).isEqualByComparingTo("1.00");
        assertThat(result.totals().payableAmount()).isEqualByComparingTo("101.00");
        assertThat(TurkishMoneyWords.toWords(new BigDecimal("0.01"))).isEqualTo("SıfırTürkLirasıBirKuruş");
    }

    @Test void secondCompanyMustNotReuseFirstCompanySenderAccount() {
        var accounts=mock(EInvoiceAccountRepository.class);
        var firstCompany=mock(EInvoiceAccount.class);
        when(organization.getId()).thenReturn(organizationId);
        when(firstCompany.getSenderVkn()).thenReturn("1111111111");
        when(accounts.findFirstByOrganizationIdAndEnabledTrueOrderByLabelAsc(organizationId)).thenReturn(Optional.of(firstCompany));
        var vault=mock(EInvoiceCredentialVault.class);
        when(vault.seal(any())).thenReturn(new com.halerp.backend.einvoice.domain.EncryptedEInvoiceCredentials(new byte[17],new byte[12],(short)1,1));
        when(accounts.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
        var organizations=mock(com.halerp.backend.organization.persistence.OrganizationRepository.class);
        when(organizations.findByIdForUpdate(organizationId)).thenReturn(Optional.of(organization));
        var seeder=new MockEInvoiceAccountSeeder(accounts,vault,organizations);
        assertThat(seeder.ensureAccountFor(organization,"2222222222").getSenderVkn())
                .as("An organization with two companies must not invoice Company B as Company A")
                .isEqualTo("2222222222");
    }
}
