package com.halerp.backend.einvoice.application;

import com.halerp.backend.customer.domain.Customer;
import com.halerp.backend.einvoice.api.dto.EInvoiceRoutingDecisionResponse;
import com.halerp.backend.einvoice.api.dto.EInvoiceSubmissionResponse;
import com.halerp.backend.einvoice.domain.EInvoiceAccount;
import com.halerp.backend.einvoice.domain.EInvoiceDocumentType;
import com.halerp.backend.einvoice.domain.EInvoiceTaxpayerCheck;
import com.halerp.backend.einvoice.persistence.EInvoiceAccountRepository;
import com.halerp.backend.einvoice.persistence.EInvoiceNumberAllocator;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.domain.Company;
import com.halerp.backend.sale.domain.Sale;
import com.halerp.backend.sale.persistence.SaleRepository;
import com.halerp.backend.shared.security.CurrentUser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.mockito.InOrder;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class SaleEInvoiceIssuanceServiceTests {
    private final SaleRepository saleRepository = mock(SaleRepository.class);
    private final EInvoiceAccountRepository accountRepository = mock(EInvoiceAccountRepository.class);
    private final EInvoiceSaleIssuanceReservationService reservationService =
            mock(EInvoiceSaleIssuanceReservationService.class);
    private final EInvoiceTaxpayerService taxpayerService = mock(EInvoiceTaxpayerService.class);
    private final EInvoiceSubmissionService submissionService = mock(EInvoiceSubmissionService.class);
    private final CurrentUser currentUser = mock(CurrentUser.class);
    private final EInvoiceNumberAllocator numberAllocator = mock(EInvoiceNumberAllocator.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-31T21:30:00Z"), ZoneOffset.UTC);
    private final org.springframework.beans.factory.support.StaticListableBeanFactory mockBeans =
            new org.springframework.beans.factory.support.StaticListableBeanFactory();
    private final SaleEInvoiceIssuanceService service = new SaleEInvoiceIssuanceService(
            saleRepository, accountRepository, reservationService, taxpayerService, submissionService,
            numberAllocator, currentUser, mockBeans.getBeanProvider(MockEInvoiceAccountSeeder.class), clock);

    private final UUID organizationId = UUID.randomUUID();
    private final UUID saleId = UUID.randomUUID();

    @Test void routesToEfaturaWhenTheCustomerVknIsInTheGibRegistry() {
        when(currentUser.organizationId()).thenReturn(organizationId);
        Sale sale = saleWithCustomer("1234567890", null);
        when(saleRepository.findForEInvoice(saleId, organizationId)).thenReturn(Optional.of(sale));
        EInvoiceAccount account = enabledAccount();
        when(accountRepository.findEligibleForCompany(eq(organizationId), any(), anyBoolean()))
                .thenReturn(java.util.List.of(account));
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
        when(saleRepository.findForEInvoice(saleId, organizationId)).thenReturn(Optional.of(sale));
        EInvoiceAccount account = enabledAccount();
        when(accountRepository.findEligibleForCompany(eq(organizationId), any(), anyBoolean()))
                .thenReturn(java.util.List.of(account));
        EInvoiceTaxpayerCheck unregistered = mock(EInvoiceTaxpayerCheck.class);
        when(unregistered.isRegistered()).thenReturn(false);
        when(taxpayerService.check(account, "1234567890")).thenReturn(unregistered);

        assertThat(service.decide(saleId).documentType()).isEqualTo(EInvoiceDocumentType.EARSIV);
    }

    @Test void fallsBackToNationalIdWhenTheCustomerHasNoVkn() {
        when(currentUser.organizationId()).thenReturn(organizationId);
        Sale sale = saleWithCustomer(null, "33333333333");
        when(saleRepository.findForEInvoice(saleId, organizationId)).thenReturn(Optional.of(sale));
        EInvoiceAccount account = enabledAccount();
        when(accountRepository.findEligibleForCompany(eq(organizationId), any(), anyBoolean()))
                .thenReturn(java.util.List.of(account));
        EInvoiceTaxpayerCheck unregistered = mock(EInvoiceTaxpayerCheck.class);
        when(taxpayerService.check(account, "33333333333")).thenReturn(unregistered);

        service.decide(saleId);
        verify(taxpayerService).check(account, "33333333333");
    }

    @Test void refusesWhenTheCustomerHasNeitherVknNorNationalId() {
        when(currentUser.organizationId()).thenReturn(organizationId);
        Sale sale = saleWithCustomer(null, null);
        when(saleRepository.findForEInvoice(saleId, organizationId)).thenReturn(Optional.of(sale));
        assertThatThrownBy(() -> service.decide(saleId)).isInstanceOf(EInvoiceInvalidRequestException.class);
    }

    @Test void refusesADifferentOrganizationsSaleAsIfItDidNotExist() {
        when(currentUser.organizationId()).thenReturn(organizationId);
        Sale sale = mock(Sale.class);
        Organization otherOrg = mock(Organization.class);
        when(otherOrg.getId()).thenReturn(UUID.randomUUID());
        when(sale.getOrganization()).thenReturn(otherOrg);
        when(saleRepository.findForEInvoice(saleId, organizationId)).thenReturn(Optional.of(sale));
        assertThatThrownBy(() -> service.decide(saleId)).isInstanceOf(EInvoiceResourceNotFoundException.class);
    }

    @Test void refusesIssuingAgainstAnIncompleteSale() {
        when(currentUser.organizationId()).thenReturn(organizationId);
        when(accountRepository.findEligibleForCompany(eq(organizationId), any(), anyBoolean()))
                .thenReturn(java.util.List.of(enabledAccount()));
        when(reservationService.reserve(saleId)).thenThrow(new EInvoiceInvalidRequestException("incomplete"));
        assertThatThrownBy(() -> service.issue(saleId, content()))
                .isInstanceOf(EInvoiceInvalidRequestException.class);
        verifyNoInteractions(taxpayerService, submissionService);
    }

    @Test void refusesIssuingASecondInvoiceWhileAnActiveOneAlreadyExists() {
        when(currentUser.organizationId()).thenReturn(organizationId);
        when(accountRepository.findEligibleForCompany(eq(organizationId), any(), anyBoolean()))
                .thenReturn(java.util.List.of(enabledAccount()));
        when(reservationService.reserve(saleId)).thenThrow(
                new EInvoiceConfigurationConflictException("already current"));

        assertThatThrownBy(() -> service.issue(saleId, content()))
                .isInstanceOf(EInvoiceConfigurationConflictException.class);
        verifyNoInteractions(taxpayerService, submissionService);
    }

    @Test void issuingDelegatesTheExternalDocumentToTheOwnedReservedLifecycle() {
        when(currentUser.organizationId()).thenReturn(organizationId);
        EInvoiceAccount account = enabledAccount();
        when(accountRepository.findEligibleForCompany(eq(organizationId), any(), anyBoolean()))
                .thenReturn(java.util.List.of(account));
        UUID token = UUID.randomUUID();
        when(reservationService.reserve(saleId)).thenReturn(
                new EInvoiceSaleIssuanceReservationService.Reservation(saleId, token, "1234567890"));
        EInvoiceTaxpayerCheck registered = mock(EInvoiceTaxpayerCheck.class);
        when(registered.isRegistered()).thenReturn(true);
        when(registered.getGibAlias()).thenReturn("urn:mail:mukellef@izibiz.com.tr");
        when(taxpayerService.check(account, "1234567890")).thenReturn(registered);
        EInvoiceSubmissionResponse expected = mock(EInvoiceSubmissionResponse.class);
        when(submissionService.issueReserved(eq(account), eq(EInvoiceDocumentType.EFATURA), eq(saleId), eq(token),
                eq("1234567890"), eq("urn:mail:mukellef@izibiz.com.tr"), any()))
                .thenReturn(expected);

        assertThat(service.issue(saleId, content())).isSameAs(expected);
        InOrder order = inOrder(reservationService, taxpayerService, submissionService);
        order.verify(reservationService).reserve(saleId);
        order.verify(taxpayerService).check(account, "1234567890");
        order.verify(submissionService).issueReserved(eq(account), eq(EInvoiceDocumentType.EFATURA),
                eq(saleId), eq(token), eq("1234567890"), eq("urn:mail:mukellef@izibiz.com.tr"), any());
    }

    @Test void earsivUsesTheSameReservationBeforeItsProviderPath() {
        when(currentUser.organizationId()).thenReturn(organizationId);
        EInvoiceAccount account = enabledAccount();
        when(accountRepository.findEligibleForCompany(eq(organizationId), any(), anyBoolean()))
                .thenReturn(java.util.List.of(account));
        UUID token = UUID.randomUUID();
        when(reservationService.reserve(saleId)).thenReturn(
                new EInvoiceSaleIssuanceReservationService.Reservation(saleId, token, "1234567890"));
        EInvoiceTaxpayerCheck unregistered = mock(EInvoiceTaxpayerCheck.class);
        when(unregistered.isRegistered()).thenReturn(false);
        when(taxpayerService.check(account, "1234567890")).thenReturn(unregistered);
        EInvoiceSubmissionResponse expected = mock(EInvoiceSubmissionResponse.class);
        when(submissionService.issueReserved(eq(account), eq(EInvoiceDocumentType.EARSIV), eq(saleId), eq(token),
                eq("1234567890"), isNull(), any())).thenReturn(expected);

        assertThat(service.issue(saleId, content())).isSameAs(expected);
    }

    @Test void preparationFailureReleasesOnlyTheOwnedReservationAndNeverStartsSubmissionSend() {
        when(currentUser.organizationId()).thenReturn(organizationId);
        EInvoiceAccount account = enabledAccount();
        when(accountRepository.findEligibleForCompany(eq(organizationId), any(), anyBoolean()))
                .thenReturn(java.util.List.of(account));
        UUID token = UUID.randomUUID();
        when(reservationService.reserve(saleId)).thenReturn(
                new EInvoiceSaleIssuanceReservationService.Reservation(saleId, token, "1234567890"));
        when(taxpayerService.check(account, "1234567890")).thenThrow(new IllegalStateException("synthetic"));

        assertThatThrownBy(() -> service.issue(saleId, content())).isInstanceOf(IllegalStateException.class);
        verify(reservationService).release(saleId, token);
        verifyNoInteractions(submissionService);
    }

    private EInvoiceAccount enabledAccount() { return mock(EInvoiceAccount.class); }
    @BeforeEach void scopedSaleFixture() {
        Sale fixture = saleWithCustomer("1234567890", null);
        when(saleRepository.findForEInvoice(saleId, organizationId)).thenReturn(Optional.of(fixture));
        clearInvocations(saleRepository);
    }
    @Test void missingContentIsRejectedOutsideExplicitMockModeBeforeAnySideEffect() {
        for (String missing : new String[]{null, "", "  "}) {
            assertThatThrownBy(() -> service.issue(saleId, missing))
                    .isInstanceOf(EInvoiceInvalidRequestException.class).hasMessageContaining("UBL-TR");
        }
        verifyNoInteractions(accountRepository, saleRepository, reservationService, taxpayerService,
                submissionService, numberAllocator);
    }

    @Test void malformedBase64NeverAcquiresAnIssuanceReservation() {
        assertThatThrownBy(() -> service.issue(saleId, "not-base64!"))
                .isInstanceOf(EInvoiceInvalidRequestException.class);
        verifyNoInteractions(reservationService, taxpayerService, submissionService, numberAllocator);
    }

    @Test void explicitMockModeLazilySeedsAnAccountUsingTheScopedSalesCompany() {
        MockEInvoiceAccountSeeder seeder = mock(MockEInvoiceAccountSeeder.class);
        mockBeans.addBean("mockSeeder", seeder);
        when(currentUser.organizationId()).thenReturn(organizationId);
        Organization organization = mock(Organization.class);
        when(currentUser.organization()).thenReturn(organization);
        Sale sale = saleWithCustomer("1234567890", null);
        Company company = mock(Company.class);
        when(company.getTaxNumber()).thenReturn("4840847211");
        when(sale.getCompany()).thenReturn(company);
        when(saleRepository.findForEInvoice(saleId, organizationId)).thenReturn(Optional.of(sale));

        EInvoiceAccount account = enabledAccount();
        when(accountRepository.findEligibleForCompany(eq(organizationId), any(), anyBoolean())).thenReturn(java.util.List.of(), java.util.List.of(account));
        when(seeder.ensureAccountFor(organization, "4840847211")).thenReturn(account);
        when(taxpayerService.check(account, "1234567890")).thenReturn(mock(EInvoiceTaxpayerCheck.class));

        assertThat(service.decide(saleId).documentType()).isEqualTo(EInvoiceDocumentType.EARSIV);
        verify(seeder).ensureAccountFor(organization, "4840847211");
        verifyNoInteractions(reservationService, submissionService, numberAllocator);
    }

    @Test void realModeNeverSeedsAnAccount() {
        when(currentUser.organizationId()).thenReturn(organizationId);

        when(accountRepository.findEligibleForCompany(eq(organizationId), any(), anyBoolean()))
                .thenReturn(java.util.List.of());
        assertThatThrownBy(() -> service.issue(saleId, content()))
                .isInstanceOf(EInvoiceInvalidRequestException.class).hasMessageContaining("hesabı");
        verifyNoInteractions(reservationService, taxpayerService, submissionService, numberAllocator);
    }

    @Test void suppliedDocumentRemainsUnchangedEvenInMockMode() {
        mockBeans.addBean("mockSeeder", mock(MockEInvoiceAccountSeeder.class));
        issuingDelegatesTheExternalDocumentToTheOwnedReservedLifecycle();
        verifyNoInteractions(numberAllocator);
        verify(submissionService).issueReserved(any(), eq(EInvoiceDocumentType.EFATURA), eq(saleId), any(),
                eq("1234567890"), any(), eq("<Invoice/>".getBytes(StandardCharsets.UTF_8)));
    }

    @Test void mockEfaturaUsesValidatedServerOwnedIdentityAndTheIstanbulYear() {
        verifyMockDocument(EInvoiceDocumentType.EFATURA, "1234567890", "urn:mail:mock&test@halerp.local");
    }

    @Test void mockEarsivUsesValidatedTcknAndAnOwnedReservation() {
        verifyMockDocument(EInvoiceDocumentType.EARSIV, "33333333333", null);
    }

    @Test void mockAllocationFailureReleasesOnlyTheOwnedReservation() {
        mockBeans.addBean("mockSeeder", mock(MockEInvoiceAccountSeeder.class));
        when(currentUser.organizationId()).thenReturn(organizationId);
        EInvoiceAccount account = enabledAccount();
        when(accountRepository.findEligibleForCompany(eq(organizationId), any(), anyBoolean()))
                .thenReturn(java.util.List.of(account));
        UUID token = UUID.randomUUID();
        when(reservationService.reserve(saleId)).thenReturn(
                new EInvoiceSaleIssuanceReservationService.Reservation(saleId, token, "1234567890"));
        when(taxpayerService.check(account, "1234567890")).thenReturn(mock(EInvoiceTaxpayerCheck.class));
        when(numberAllocator.next(organizationId, "EAR", 2027)).thenThrow(new IllegalStateException("allocation"));

        assertThatThrownBy(() -> service.issue(saleId, null)).isInstanceOf(IllegalStateException.class);
        verify(reservationService).release(saleId, token);
        verifyNoInteractions(submissionService);
    }

    private void verifyMockDocument(EInvoiceDocumentType type, String receiver, String alias) {
        mockBeans.addBean("mockSeeder", mock(MockEInvoiceAccountSeeder.class));
        when(currentUser.organizationId()).thenReturn(organizationId);
        EInvoiceAccount account = enabledAccount();
        when(account.getSenderVkn()).thenReturn("4840847211");
        when(accountRepository.findEligibleForCompany(eq(organizationId), any(), anyBoolean()))
                .thenReturn(java.util.List.of(account));
        UUID token = UUID.randomUUID();
        when(reservationService.reserve(saleId)).thenReturn(
                new EInvoiceSaleIssuanceReservationService.Reservation(saleId, token, receiver));
        EInvoiceTaxpayerCheck check = mock(EInvoiceTaxpayerCheck.class);
        when(check.isRegistered()).thenReturn(type == EInvoiceDocumentType.EFATURA);
        when(check.getGibAlias()).thenReturn(alias);
        when(taxpayerService.check(account, receiver)).thenReturn(check);
        String series = type == EInvoiceDocumentType.EFATURA ? "EFT" : "EAR";
        String number = series + "2027000000001";
        when(numberAllocator.next(organizationId, series, 2027)).thenReturn(number);
        EInvoiceSubmissionResponse expected = mock(EInvoiceSubmissionResponse.class);
        when(submissionService.issueReserved(eq(account), eq(type), eq(saleId), eq(token), eq(receiver),
                nullable(String.class), any())).thenReturn(expected);

        assertThat(service.issue(saleId, null)).isSameAs(expected);
        var content = org.mockito.ArgumentCaptor.forClass(byte[].class);
        InOrder order = inOrder(reservationService, taxpayerService, numberAllocator, submissionService);
        order.verify(reservationService).reserve(saleId);
        order.verify(taxpayerService).check(account, receiver);
        order.verify(numberAllocator).next(organizationId, series, 2027);
        order.verify(submissionService).issueReserved(eq(account), eq(type), eq(saleId), eq(token),
                eq(receiver), nullable(String.class), content.capture());
        var validated = new EInvoiceDocumentIdentityValidator().validate(content.getValue(),
                new EInvoiceDocumentIdentityValidator.ExpectedIdentity(type, "4840847211", receiver, alias, null, null));
        assertThat(validated.invoiceNumber()).isEqualTo(number);
        assertThat(UUID.fromString(validated.invoiceUuid())).isNotNull();
        verify(reservationService, never()).release(any(), any());
    }

    private Sale saleWithCustomer(String vkn, String nationalId) {
        Sale sale = mock(Sale.class);
        Organization organization = mock(Organization.class);
        when(organization.getId()).thenReturn(organizationId);
        when(sale.getOrganization()).thenReturn(organization);
        Customer customer = mock(Customer.class);
        when(customer.getTaxNumber()).thenReturn(vkn);
        when(customer.getNationalId()).thenReturn(nationalId);
        when(sale.getCustomer()).thenReturn(customer);
        Company company=mock(Company.class);when(company.getId()).thenReturn(UUID.randomUUID());when(sale.getCompany()).thenReturn(company);
        return sale;
    }
    private String content() { return Base64.getEncoder().encodeToString("<Invoice/>".getBytes(StandardCharsets.UTF_8)); }
}
