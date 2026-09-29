package com.halerp.backend.einvoice.application;

import com.halerp.backend.customer.domain.Customer;
import com.halerp.backend.customer.domain.CustomerType;
import com.halerp.backend.customer.persistence.CustomerRepository;
import com.halerp.backend.einvoice.application.port.EInvoiceProviderPort;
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
    @Autowired EInvoiceSubmissionRepository submissions;
    @Autowired EInvoiceSaleIssuanceReservationRepository reservations;
    @Autowired EInvoiceSaleIssuanceReservationService reservationService;
    @MockitoBean CurrentUser currentUser;
    @MockitoBean EInvoiceProviderPort provider;

    @Test
    void twoConcurrentRequestsForTheSameSaleProduceOneDatabaseReservationAndOneConflict() throws Exception {
        String suffix = UUID.randomUUID().toString();
        Organization organization = organizations.saveAndFlush(
                new Organization("E-document reservation organization", "EDR-" + suffix));
        Company company = companies.saveAndFlush(
                new Company(organization, "E-document reservation company", null, null, null, null, null));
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

        CyclicBarrier start = new CyclicBarrier(2);
        UUID saleId = sale.getId();
        try (var workers = Executors.newFixedThreadPool(2)) {
            var first = workers.submit(() -> reserveAfterBarrier(start, saleId));
            var second = workers.submit(() -> reserveAfterBarrier(start, saleId));

            List<Outcome> outcomes = List.of(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS));
            assertThat(outcomes).containsExactlyInAnyOrder(Outcome.RESERVED, Outcome.CONFLICTED);
        }

        assertThat(reservations.count()).isEqualTo(1);
        assertThat(submissions.countByOrganizationIdAndSaleIdAndStatusNotIn(organization.getId(), saleId,
                EInvoiceSaleIssuanceReservationService.TERMINAL_STATUSES)).isZero();
        verifyNoInteractions(provider);
    }

    private Outcome reserveAfterBarrier(CyclicBarrier start, UUID saleId) throws Exception {
        start.await(10, TimeUnit.SECONDS);
        try {
            reservationService.reserve(saleId);
            return Outcome.RESERVED;
        } catch (EInvoiceConfigurationConflictException expected) {
            return Outcome.CONFLICTED;
        }
    }

    private enum Outcome { RESERVED, CONFLICTED }
}
