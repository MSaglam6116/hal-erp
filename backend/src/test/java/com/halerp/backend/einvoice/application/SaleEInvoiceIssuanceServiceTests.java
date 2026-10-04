package com.halerp.backend.einvoice.application;

import com.halerp.backend.customer.domain.Customer;
import com.halerp.backend.einvoice.api.dto.EInvoiceRoutingDecisionResponse;
import com.halerp.backend.einvoice.api.dto.EInvoiceSubmissionResponse;
import com.halerp.backend.einvoice.domain.EInvoiceAccount;
import com.halerp.backend.einvoice.domain.EInvoiceDocumentType;
import com.halerp.backend.einvoice.domain.EInvoiceSubmission;
import com.halerp.backend.einvoice.domain.EInvoiceSubmissionStatus;
import com.halerp.backend.einvoice.domain.EInvoiceTaxpayerCheck;
import com.halerp.backend.einvoice.persistence.EInvoiceAccountRepository;
import com.halerp.backend.einvoice.persistence.EInvoiceNumberAllocator;
import com.halerp.backend.einvoice.persistence.EInvoiceSubmissionRepository;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.sale.domain.Sale;
import com.halerp.backend.sale.domain.SaleStatus;
import com.halerp.backend.sale.persistence.SaleRepository;
import com.halerp.backend.shared.security.CurrentUser;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class SaleEInvoiceIssuanceServiceTests {
    private final SaleRepository saleRepository = mock(SaleRepository.class);
    private final EInvoiceAccountRepository accountRepository = mock(EInvoiceAccountRepository.class);
    private final EInvoiceSubmissionRepository submissionRepository = mock(EInvoiceSubmissionRepository.class);
    private final EInvoiceTaxpayerService taxpayerService = mock(EInvoiceTaxpayerService.class);
    private final EInvoiceSubmissionService submissionService = mock(EInvoiceSubmissionService.class);
    private final EInvoiceNumberAllocator numberAllocator = mock(EInvoiceNumberAllocator.class);
    private final CurrentUser currentUser = mock(CurrentUser.class);
    private final SaleEInvoiceIssuanceService service = new SaleEInvoiceIssuanceService(
            saleRepository, accountRepository, submissionRepository, taxpayerService, submissionService,
            numberAllocator, currentUser, new org.springframework.beans.factory.support.StaticListableBeanFactory()
                    .getBeanProvider(com.halerp.backend.einvoice.application.MockEInvoiceAccountSeeder.class));

    private final UUID organizationId = UUID.randomUUID();
    private final UUID saleId = UUID.randomUUID();

    @Test void routesToEfaturaWhenTheCustomerVknIsInTheGibRegistry() {
        when(currentUser.organizationId()).thenReturn(organizationId);
        Sale sale = saleWithCustomer("1234567890", null);
        when(saleRepository.findById(saleId)).thenReturn(Optional.of(sale));
        EInvoiceAccount account = enabledAccount();
        when(accountRepository.findFirstByOrganizationIdAndEnabledTrueOrderByLabelAsc(organizationId))
                .thenReturn(Optional.of(account));
        EInvoiceTaxpayerCheck registered = mock(EInvoiceTaxpayerCheck.class);
        when(registered.isRegistered()).thenReturn(true);
        when(registered.getGibAlias()).thenReturn("urn:mail:mukellef@izibiz.com.tr");
        when(taxpayerService.check(account, "1234567890")).thenReturn(registered);

        EInvoiceRoutingDecisionResponse decision = service.decide(saleId);

        assertThat(decision.documentType()).isEqualTo(EInvoiceDocumentType.EFATURA);
        assertThat(decision.taxpayerRegistered()).isTrue();
        assertThat(decision.customerVkn()).isEqualTo("1234567890");
    }

    @Test void routesToEarsivWhenTheCustomerVknIsNotInTheGibRegistry() {
        when(currentUser.organizationId()).thenReturn(organizationId);
        Sale sale = saleWithCustomer("1234567890", null);
        when(saleRepository.findById(saleId)).thenReturn(Optional.of(sale));
        EInvoiceAccount account = enabledAccount();
        when(accountRepository.findFirstByOrganizationIdAndEnabledTrueOrderByLabelAsc(organizationId))
                .thenReturn(Optional.of(account));
        EInvoiceTaxpayerCheck unregistered = mock(EInvoiceTaxpayerCheck.class);
        when(unregistered.isRegistered()).thenReturn(false);
        when(taxpayerService.check(account, "1234567890")).thenReturn(unregistered);

        assertThat(service.decide(saleId).documentType()).isEqualTo(EInvoiceDocumentType.EARSIV);
    }

    @Test void fallsBackToNationalIdWhenTheCustomerHasNoVkn() {
        when(currentUser.organizationId()).thenReturn(organizationId);
        Sale sale = saleWithCustomer(null, "33333333333");
        when(saleRepository.findById(saleId)).thenReturn(Optional.of(sale));
        EInvoiceAccount account = enabledAccount();
        when(accountRepository.findFirstByOrganizationIdAndEnabledTrueOrderByLabelAsc(organizationId))
                .thenReturn(Optional.of(account));
        EInvoiceTaxpayerCheck unregistered = mock(EInvoiceTaxpayerCheck.class);
        when(taxpayerService.check(account, "33333333333")).thenReturn(unregistered);

        service.decide(saleId);
        verify(taxpayerService).check(account, "33333333333");
    }

    @Test void refusesWhenTheCustomerHasNeitherVknNorNationalId() {
        when(currentUser.organizationId()).thenReturn(organizationId);
        Sale sale = saleWithCustomer(null, null);
        when(saleRepository.findById(saleId)).thenReturn(Optional.of(sale));
        assertThatThrownBy(() -> service.decide(saleId)).isInstanceOf(EInvoiceInvalidRequestException.class);
    }

    @Test void refusesADifferentOrganizationsSaleAsIfItDidNotExist() {
        when(currentUser.organizationId()).thenReturn(organizationId);
        Sale sale = mock(Sale.class);
        Organization otherOrg = mock(Organization.class);
        when(otherOrg.getId()).thenReturn(UUID.randomUUID());
        when(sale.getOrganization()).thenReturn(otherOrg);
        when(saleRepository.findById(saleId)).thenReturn(Optional.of(sale));
        assertThatThrownBy(() -> service.decide(saleId)).isInstanceOf(EInvoiceResourceNotFoundException.class);
    }

    @Test void refusesIssuingAgainstAnIncompleteSale() {
        when(currentUser.organizationId()).thenReturn(organizationId);
        Sale sale = saleWithCustomer("1234567890", null);
        when(sale.getStatus()).thenReturn(SaleStatus.DRAFT);
        when(saleRepository.findById(saleId)).thenReturn(Optional.of(sale));
        assertThatThrownBy(() -> service.issue(saleId, content()))
                .isInstanceOf(EInvoiceInvalidRequestException.class);
        verifyNoInteractions(submissionService, numberAllocator);
    }

    @Test void refusesIssuingASecondInvoiceWhileAnActiveOneAlreadyExists() {
        when(currentUser.organizationId()).thenReturn(organizationId);
        Sale sale = saleWithCustomer("1234567890", null);
        when(sale.getStatus()).thenReturn(SaleStatus.COMPLETED);
        when(saleRepository.findById(saleId)).thenReturn(Optional.of(sale));
        EInvoiceSubmission existing = mock(EInvoiceSubmission.class);
        when(existing.getStatus()).thenReturn(EInvoiceSubmissionStatus.PROCESSING);
        when(existing.getInvoiceNumber()).thenReturn("EFT2026000000001");
        when(submissionRepository.findFirstByOrganizationIdAndSaleIdOrderByCreatedAtDesc(organizationId, saleId))
                .thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.issue(saleId, content()))
                .isInstanceOf(EInvoiceConfigurationConflictException.class);
        verifyNoInteractions(submissionService);
    }

    @Test void issuingAllocatesAYearAwareSeriesNumberAndDelegatesToSubmissionService() {
        when(currentUser.organizationId()).thenReturn(organizationId);
        Sale sale = saleWithCustomer("1234567890", null);
        when(sale.getStatus()).thenReturn(SaleStatus.COMPLETED);
        when(saleRepository.findById(saleId)).thenReturn(Optional.of(sale));
        when(submissionRepository.findFirstByOrganizationIdAndSaleIdOrderByCreatedAtDesc(organizationId, saleId))
                .thenReturn(Optional.empty());
        EInvoiceAccount account = enabledAccount();
        when(accountRepository.findFirstByOrganizationIdAndEnabledTrueOrderByLabelAsc(organizationId))
                .thenReturn(Optional.of(account));
        EInvoiceTaxpayerCheck registered = mock(EInvoiceTaxpayerCheck.class);
        when(registered.isRegistered()).thenReturn(true);
        when(registered.getGibAlias()).thenReturn("urn:mail:mukellef@izibiz.com.tr");
        when(taxpayerService.check(account, "1234567890")).thenReturn(registered);
        when(numberAllocator.next(eq(organizationId), eq("EFT"), anyInt())).thenReturn("EFT2026000000001");
        EInvoiceSubmissionResponse expected = mock(EInvoiceSubmissionResponse.class);
        when(submissionService.issue(eq(account), eq(EInvoiceDocumentType.EFATURA), eq(saleId),
                eq("EFT2026000000001"), any(), eq("1234567890"), eq("urn:mail:mukellef@izibiz.com.tr"), any()))
                .thenReturn(expected);

        assertThat(service.issue(saleId, content())).isSameAs(expected);
    }

    private EInvoiceAccount enabledAccount() { return mock(EInvoiceAccount.class); }
    private Sale saleWithCustomer(String vkn, String nationalId) {
        Sale sale = mock(Sale.class);
        Organization organization = mock(Organization.class);
        when(organization.getId()).thenReturn(organizationId);
        when(sale.getOrganization()).thenReturn(organization);
        Customer customer = mock(Customer.class);
        when(customer.getTaxNumber()).thenReturn(vkn);
        when(customer.getNationalId()).thenReturn(nationalId);
        when(sale.getCustomer()).thenReturn(customer);
        return sale;
    }
    private String content() { return Base64.getEncoder().encodeToString("<Invoice/>".getBytes(StandardCharsets.UTF_8)); }
}
