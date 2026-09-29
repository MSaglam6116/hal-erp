package com.halerp.backend.einvoice.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.customer.domain.Customer;
import com.halerp.backend.customer.domain.CustomerType;
import com.halerp.backend.customer.persistence.CustomerRepository;
import com.halerp.backend.einvoice.application.port.EInvoiceProviderAuthentication;
import com.halerp.backend.einvoice.application.port.EInvoiceProviderPort;
import com.halerp.backend.einvoice.domain.EInvoiceAccount;
import com.halerp.backend.einvoice.domain.EInvoiceDocumentType;
import com.halerp.backend.einvoice.domain.EInvoiceSubmission;
import com.halerp.backend.einvoice.domain.EInvoiceSubmissionStatus;
import com.halerp.backend.einvoice.domain.EncryptedEInvoiceCredentials;
import com.halerp.backend.einvoice.integration.security.EInvoiceCredentials;
import com.halerp.backend.einvoice.persistence.EInvoiceAccountRepository;
import com.halerp.backend.einvoice.persistence.EInvoiceSubmissionRepository;
import com.halerp.backend.organization.domain.Branch;
import com.halerp.backend.organization.domain.Company;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.organization.persistence.CompanyRepository;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.sale.domain.Sale;
import com.halerp.backend.sale.persistence.SaleRepository;
import com.halerp.backend.shared.security.CurrentUser;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest
class EInvoiceArchiveCancellationPostgresTests {
    @Autowired OrganizationRepository organizations;
    @Autowired CompanyRepository companies;
    @Autowired BranchRepository branches;
    @Autowired CustomerRepository customers;
    @Autowired SaleRepository sales;
    @Autowired EInvoiceAccountRepository accounts;
    @Autowired EInvoiceSubmissionRepository submissions;
    @Autowired EInvoiceSubmissionWriter writer;
    @MockitoBean CurrentUser currentUser;
    @MockitoBean AuditService audit;
    @MockitoBean EInvoiceProviderPort provider;

    @Test
    void twoConcurrentCancellationClaimsAllowOnlyOneRequestToReachProviderBoundary() throws Exception {
        String suffix = UUID.randomUUID().toString();
        Organization organization = organizations.saveAndFlush(
                new Organization("Archive cancellation organization", "EAC-" + suffix));
        Company company = companies.saveAndFlush(
                new Company(organization, "Archive cancellation company", null, null, null, null, null));
        Branch branch = branches.saveAndFlush(
                new Branch(company, "Archive cancellation branch", "EAC-" + suffix,
                        "Test city", null, null, null));
        Customer customer = customers.saveAndFlush(new Customer(organization, CustomerType.COMPANY,
                "Archive cancellation customer", null, "1234567890", null, null, null,
                null, null, null));
        Sale sale = new Sale(organization, company, branch, customer, "EAC-" + suffix, LocalDate.now(),
                null, new BigDecimal("100.00"), new BigDecimal("100.00"));
        sale.complete(BigDecimal.ZERO.setScale(2), new BigDecimal("100.00"));
        sale = sales.saveAndFlush(sale);
        EInvoiceAccount account = accounts.saveAndFlush(new EInvoiceAccount(organization,
                "Archive cancellation account " + suffix, "test", "1234567890",
                "urn:mail:archive-test", new EncryptedEInvoiceCredentials(
                new byte[17], new byte[12], (short) 1, 1), Instant.now()));
        EInvoiceSubmission submission = new EInvoiceSubmission(organization, account, EInvoiceDocumentType.EARSIV,
                sale.getId(), "EAR2026000000001", "b3f1c2f0-1111-2222-3333-444455556666",
                "1234567890", null);
        submission.recordSendAttempt(true, Instant.now(), null, null, "fixture-web-key");
        submission = submissions.saveAndFlush(submission);
        when(currentUser.organizationId()).thenReturn(organization.getId());
        EInvoiceProviderAuthentication authentication = EInvoiceProviderAuthentication.forAccount(account,
                new EInvoiceCredentials("fixture-user", "fixture-password"));

        CyclicBarrier start = new CyclicBarrier(2);
        UUID submissionId = submission.getId();
        try (var workers = Executors.newFixedThreadPool(2)) {
            var first = workers.submit(() -> claimAndCrossProviderBoundary(start, submissionId, authentication));
            var second = workers.submit(() -> claimAndCrossProviderBoundary(start, submissionId, authentication));

            List<Outcome> outcomes = List.of(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS));
            assertThat(outcomes).containsExactlyInAnyOrder(Outcome.CLAIMED, Outcome.CONFLICTED);
        }

        EInvoiceSubmission current = submissions.findById(submissionId).orElseThrow();
        assertThat(current.getStatus()).isEqualTo(EInvoiceSubmissionStatus.CANCELLATION_PENDING);
        assertThat(current.getCancellationToken()).isNotNull();
        verify(provider, times(1)).cancelArchiveInvoice(any(),
                any(String.class), any(String.class), any(String.class));
    }

    private Outcome claimAndCrossProviderBoundary(CyclicBarrier start, UUID submissionId,
                                                  EInvoiceProviderAuthentication authentication) throws Exception {
        start.await(10, TimeUnit.SECONDS);
        try {
            EInvoiceSubmissionWriter.CancellationClaim claim = writer.reserveCancellation(submissionId, "reason");
            provider.cancelArchiveInvoice(authentication, claim.invoiceUuid(), claim.invoiceNumber(), claim.reason());
            return Outcome.CLAIMED;
        } catch (EInvoiceConfigurationConflictException expected) {
            return Outcome.CONFLICTED;
        }
    }

    private enum Outcome { CLAIMED, CONFLICTED }
}
