package com.halerp.backend.einvoice.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.customer.domain.*;
import com.halerp.backend.customer.persistence.CustomerRepository;
import com.halerp.backend.einvoice.domain.*;
import com.halerp.backend.einvoice.integration.security.*;
import com.halerp.backend.einvoice.persistence.*;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.organization.persistence.*;
import com.halerp.backend.sale.domain.Sale;
import com.halerp.backend.sale.persistence.SaleRepository;
import com.halerp.backend.shared.security.CurrentUser;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Committed fixtures and authoritative rereads; only the explicitly selected local mock provider runs. */
@SpringBootTest(properties={"spring.config.import=", "spring.jpa.open-in-view=false", "halerp.einvoice.provider=mock"})
class MockSaleEInvoiceIssuancePostgresTests {
    @Autowired Environment environment;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager manager;
    @Autowired OrganizationRepository organizations;
    @Autowired CompanyRepository companies;
    @Autowired BranchRepository branches;
    @Autowired CustomerRepository customers;
    @Autowired SaleRepository sales;
    @Autowired EInvoiceSubmissionRepository submissions;
    @Autowired SaleEInvoiceIssuanceService issuance;
    @Autowired EInvoiceSubmissionService service;
    @Autowired SaleInvoicePreviewService preview;
    @MockitoBean CurrentUser current;
    @MockitoBean AuditService audit;
    @MockitoBean EInvoiceCredentialVault vault;

    record Fixture(UUID org, UUID sale) {}

    @BeforeEach void isolated() {
        assertThat(environment.getProperty("halerp.test-database.isolated", Boolean.class)).isTrue();
        assertThat(jdbc.queryForObject("show server_version", String.class)).startsWith("17.");
        assertThat(environment.getProperty("halerp.einvoice.transport.enabled", Boolean.class)).isFalse();
        when(vault.seal(any())).thenReturn(new EncryptedEInvoiceCredentials(new byte[17], new byte[12], (short)1, 1));
        when(vault.open(any())).thenReturn(new EInvoiceCredentials("synthetic-user", "synthetic-password"));
    }

    Fixture fixture(boolean registered) {
        Fixture fixture = new TransactionTemplate(manager).execute(status -> {
            String suffix = UUID.randomUUID().toString();
            Organization org = organizations.saveAndFlush(new Organization("Synthetic mock merge", "MOCK-" + suffix));
            Company company = companies.saveAndFlush(new Company(org, "Synthetic company", null, "1111111111", null, null, null));
            Branch branch = branches.saveAndFlush(new Branch(company, "Synthetic branch", "MAIN", "Synthetic city", null, null, null));
            Customer customer = customers.saveAndFlush(new Customer(org, registered ? CustomerType.COMPANY : CustomerType.INDIVIDUAL,
                    "Synthetic customer", registered ? null : "11111111111", registered ? "2222222222" : null,
                    null, null, null, null, null, null));
            Sale sale = new Sale(org, company, branch, customer, "MOCK-" + suffix, LocalDate.of(2026, 10, 5), null,
                    new BigDecimal("100.00"), new BigDecimal("100.00"));
            sale.complete(BigDecimal.ZERO, new BigDecimal("100.00"));
            return new Fixture(org.getId(), sales.saveAndFlush(sale).getId());
        });
        when(current.organizationId()).thenReturn(fixture.org());
        when(current.organization()).thenReturn(organizations.findById(fixture.org()).orElseThrow());
        assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
        return fixture;
    }

    @Test void omittedDemoContentIssuesBoundArchiveAndPreviewThenRejectsDuplicate() {
        verifyIssuance(false);
    }

    @Test void omittedDemoContentIssuesBoundInvoiceAndRefreshThenRejectsDuplicate() {
        verifyIssuance(true);
    }

    void verifyIssuance(boolean registered) {
        Fixture f = fixture(registered);
        var issued = issuance.issue(f.sale(), null);
        assertThat(issued.saleId()).isEqualTo(f.sale());
        assertThat(issued.documentType()).isEqualTo(registered ? EInvoiceDocumentType.EFATURA : EInvoiceDocumentType.EARSIV);
        var refreshed = service.refreshStatus(issued.id());
        assertThat(refreshed.status()).isEqualTo(EInvoiceSubmissionStatus.SUCCESS);
        assertThat(submissions.findById(issued.id()).orElseThrow().getStatus()).isEqualTo(EInvoiceSubmissionStatus.SUCCESS);
        assertThat(jdbc.queryForObject("select count(*) from einvoice_sale_issuance_reservations where sale_id=?", Integer.class, f.sale())).isZero();
        assertThat(jdbc.queryForObject("select current_value from einvoice_number_sequences where organization_id=?", Long.class, f.org())).isEqualTo(1L);
        var snapshot = preview.preview(f.sale());
        assertThat(snapshot.saleId()).isEqualTo(f.sale());
        assertThat(snapshot.invoiceNumber()).isEqualTo(issued.invoiceNumber());
        assertThat(snapshot.ettn()).isEqualTo(issued.invoiceUuid().toUpperCase());
        assertThat(snapshot.mockProvider()).isTrue();
        assertThatThrownBy(() -> issuance.issue(f.sale(), null)).isInstanceOf(EInvoiceConfigurationConflictException.class);
        assertThat(jdbc.queryForObject("select count(*) from einvoice_submissions where sale_id=?", Integer.class, f.sale())).isEqualTo(1);
        assertThat(jdbc.queryForObject("select current_value from einvoice_number_sequences where organization_id=?", Long.class, f.org())).isEqualTo(1L);
    }
}
