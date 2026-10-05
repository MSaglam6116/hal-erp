package com.halerp.backend.einvoice.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.customer.domain.Customer;
import com.halerp.backend.customer.domain.CustomerType;
import com.halerp.backend.customer.persistence.CustomerRepository;
import com.halerp.backend.einvoice.application.port.EInvoiceProviderPort;
import com.halerp.backend.einvoice.domain.EInvoiceAccount;
import com.halerp.backend.einvoice.domain.EInvoiceDocumentType;
import com.halerp.backend.einvoice.domain.EInvoiceSubmission;
import com.halerp.backend.einvoice.domain.EInvoiceSubmissionStatus;
import com.halerp.backend.einvoice.domain.EncryptedEInvoiceCredentials;
import com.halerp.backend.einvoice.persistence.EInvoiceAccountRepository;
import com.halerp.backend.einvoice.persistence.EInvoiceSaleIssuanceReservationRepository;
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
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@SpringBootTest
class EInvoiceSaleIssuanceReservationPostgresTests {
    @Autowired OrganizationRepository organizations;
    @Autowired CompanyRepository companies;
    @Autowired BranchRepository branches;
    @Autowired CustomerRepository customers;
    @Autowired SaleRepository sales;
    @Autowired EInvoiceAccountRepository accounts;
    @Autowired EInvoiceSubmissionRepository submissions;
    @Autowired EInvoiceSaleIssuanceReservationRepository reservations;
    @Autowired EInvoiceSaleIssuanceReservationService reservationService;
    @Autowired EInvoiceSubmissionWriter submissionWriter;
    @MockitoBean CurrentUser currentUser;
    @MockitoBean AuditService auditService;
    @MockitoBean EInvoiceProviderPort provider;

    @Test
    void twoConcurrentRequestsForTheSameSaleProduceOneDatabaseReservationAndOneConflict() throws Exception {
        String suffix = UUID.randomUUID().toString();
        Organization organization = organizations.saveAndFlush(
                new Organization("E-document reservation organization", "EDR-" + suffix));
        Company company = companies.saveAndFlush(
                new Company(organization, "E-document reservation company", null, "1234567890", null, null, null));
        Branch branch = branches.saveAndFlush(
                new Branch(company, "E-document reservation branch", "EDR-" + suffix, "Test city",
                        null, null, null));
        Customer customer = customers.saveAndFlush(new Customer(organization, CustomerType.COMPANY,
                "E-document reservation customer", null, "1234567890", null, null, null,
                null, null, null));
        Sale sale = new Sale(organization, company, branch, customer, "EDR-" + suffix, LocalDate.now(),
                null, new BigDecimal("100.00"), new BigDecimal("100.00"));
        sale.complete(BigDecimal.ZERO.setScale(2), new BigDecimal("100.00"));
        sale = sales.saveAndFlush(sale);
        when(currentUser.organizationId()).thenReturn(organization.getId());
        when(currentUser.organization()).thenReturn(organization);

        CyclicBarrier start = new CyclicBarrier(2);
        UUID saleId = sale.getId();
        try (var workers = Executors.newFixedThreadPool(2)) {
            var first = workers.submit(() -> reserveAfterBarrier(start, saleId));
            var second = workers.submit(() -> reserveAfterBarrier(start, saleId));

            List<Outcome> outcomes = List.of(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS));
            assertThat(outcomes).filteredOn(outcome -> outcome.reservation() != null).hasSize(1);
            assertThat(outcomes).filteredOn(Outcome::conflicted).hasSize(1);

            EInvoiceSaleIssuanceReservationService.Reservation winner = outcomes.stream()
                    .map(Outcome::reservation)
                    .filter(java.util.Objects::nonNull)
                    .findFirst()
                    .orElseThrow();
            EInvoiceAccount account = new EInvoiceAccount(organization,
                    "Issuance reservation account " + suffix, "test", "1234567890",
                    "urn:mail:issuance-test", new EncryptedEInvoiceCredentials(
                    new byte[17], new byte[12], (short) 1, 1), Instant.now());
            account.setEnabled(true);
            account = accounts.saveAndFlush(account);
            String invoiceUuid = UUID.randomUUID().toString();
            EInvoiceSubmission pending = submissionWriter.createPendingReserved(account,
                    EInvoiceDocumentType.EARSIV, saleId, winner.token(), "EAR2026000000001",
                    invoiceUuid, "1234567890", null, EInvoiceTestDocumentFactory.invoice("EAR2026000000001", invoiceUuid, "EARSIVFATURA", "1234567890", "1234567890", null));

            assertThat(pending.getStatus()).isEqualTo(EInvoiceSubmissionStatus.PENDING);
        }

        assertThat(reservations.findById(saleId)).isEmpty();
        assertThat(submissions.countByOrganizationIdAndSaleIdAndStatusNotIn(organization.getId(), saleId,
                EInvoiceSaleIssuanceReservationService.TERMINAL_STATUSES)).isEqualTo(1);
        verifyNoInteractions(provider);
    }

    @Test
    void terminalHistoricalSubmissionDoesNotBlockANewSaleReservation() {
        String suffix = UUID.randomUUID().toString();
        Organization organization = organizations.saveAndFlush(
                new Organization("Terminal history organization", "EDT-" + suffix));
        Company company = companies.saveAndFlush(
                new Company(organization, "Terminal history company", null, null, null, null, null));
        Branch branch = branches.saveAndFlush(
                new Branch(company, "Terminal history branch", "EDT-" + suffix, "Test city",
                        null, null, null));
        Customer customer = customers.saveAndFlush(new Customer(organization, CustomerType.COMPANY,
                "Terminal history customer", null, "1234567890", null, null, null,
                null, null, null));
        Sale sale = new Sale(organization, company, branch, customer, "EDT-" + suffix, LocalDate.now(),
                null, new BigDecimal("100.00"), new BigDecimal("100.00"));
        sale.complete(BigDecimal.ZERO.setScale(2), new BigDecimal("100.00"));
        sale = sales.saveAndFlush(sale);
        EInvoiceAccount account = accounts.saveAndFlush(new EInvoiceAccount(organization,
                "Terminal history account " + suffix, "test", "1234567890",
                "urn:mail:terminal-test", new EncryptedEInvoiceCredentials(
                new byte[17], new byte[12], (short) 1, 1), Instant.now()));
        EInvoiceSubmission terminal = new EInvoiceSubmission(organization, account,
                EInvoiceDocumentType.EFATURA, sale.getId(), "FAT2026000000001",
                UUID.randomUUID().toString(), "1234567890", "urn:mail:receiver-test");
        terminal.recordStatus(Instant.now(), "1110", "Rejected fixture", null);
        submissions.saveAndFlush(terminal);
        when(currentUser.organizationId()).thenReturn(organization.getId());

        EInvoiceSaleIssuanceReservationService.Reservation reservation = reservationService.reserve(sale.getId());

        assertThat(terminal.getStatus()).isEqualTo(EInvoiceSubmissionStatus.FAILED);
        assertThat(reservation.saleId()).isEqualTo(sale.getId());
        assertThat(reservations.findById(sale.getId())).isPresent();
        verifyNoInteractions(provider);
    }

    private Outcome reserveAfterBarrier(CyclicBarrier start, UUID saleId) throws Exception {
        start.await(10, TimeUnit.SECONDS);
        try {
            return new Outcome(reservationService.reserve(saleId), false);
        } catch (EInvoiceConfigurationConflictException expected) {
            return new Outcome(null, true);
        }
    }

    private record Outcome(EInvoiceSaleIssuanceReservationService.Reservation reservation, boolean conflicted) {}
}
