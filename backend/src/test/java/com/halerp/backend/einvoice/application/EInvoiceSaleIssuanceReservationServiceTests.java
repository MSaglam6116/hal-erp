package com.halerp.backend.einvoice.application;

import com.halerp.backend.customer.domain.Customer;
import com.halerp.backend.einvoice.domain.EInvoiceSaleIssuanceReservation;
import com.halerp.backend.einvoice.domain.EInvoiceSubmission;
import com.halerp.backend.einvoice.persistence.EInvoiceSaleIssuanceReservationRepository;
import com.halerp.backend.einvoice.persistence.EInvoiceSubmissionRepository;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.sale.domain.Sale;
import com.halerp.backend.sale.domain.SaleStatus;
import com.halerp.backend.sale.persistence.SaleRepository;
import com.halerp.backend.shared.security.CurrentUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class EInvoiceSaleIssuanceReservationServiceTests {
    private final SaleRepository sales = mock(SaleRepository.class);
    private final EInvoiceSubmissionRepository submissions = mock(EInvoiceSubmissionRepository.class);
    private final EInvoiceSaleIssuanceReservationRepository reservations =
            mock(EInvoiceSaleIssuanceReservationRepository.class);
    private final CurrentUser currentUser = mock(CurrentUser.class);
    private final EInvoiceSaleIssuanceReservationService service =
            new EInvoiceSaleIssuanceReservationService(sales, submissions, reservations, currentUser);
    private final UUID organizationId = UUID.randomUUID();
    private final UUID saleId = UUID.randomUUID();
    private final Sale sale = mock(Sale.class);

    @BeforeEach void setUp() {
        Organization organization = mock(Organization.class);
        Customer customer = mock(Customer.class);
        when(currentUser.organizationId()).thenReturn(organizationId);
        when(organization.getId()).thenReturn(organizationId);
        when(customer.getTaxNumber()).thenReturn("1234567890");
        when(sale.getOrganization()).thenReturn(organization);
        when(sale.getCustomer()).thenReturn(customer);
        when(sale.getStatus()).thenReturn(SaleStatus.COMPLETED);
        when(sales.findByIdForUpdate(saleId)).thenReturn(Optional.of(sale));
        when(submissions.findFirstByOrganizationIdAndSaleIdAndStatusNotInOrderByCreatedAtDesc(
                organizationId, saleId, EInvoiceSaleIssuanceReservationService.TERMINAL_STATUSES))
                .thenReturn(Optional.empty());
        when(reservations.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test void firstIssuanceLocksTheSaleChecksCurrentLifecycleAndPersistsOneReservation() {
        EInvoiceSaleIssuanceReservationService.Reservation result = service.reserve(saleId);

        assertThat(result.saleId()).isEqualTo(saleId);
        assertThat(result.customerIdentifier()).isEqualTo("1234567890");
        ArgumentCaptor<EInvoiceSaleIssuanceReservation> captured =
                ArgumentCaptor.forClass(EInvoiceSaleIssuanceReservation.class);
        verify(reservations).saveAndFlush(captured.capture());
        assertThat(captured.getValue().getOrganizationId()).isEqualTo(organizationId);
        assertThat(captured.getValue().getReservationToken()).isEqualTo(result.token());
        InOrder order = inOrder(sales, submissions, reservations);
        order.verify(sales).findByIdForUpdate(saleId);
        order.verify(submissions).findFirstByOrganizationIdAndSaleIdAndStatusNotInOrderByCreatedAtDesc(
                organizationId, saleId, EInvoiceSaleIssuanceReservationService.TERMINAL_STATUSES);
        order.verify(reservations).existsById(saleId);
        order.verify(reservations).saveAndFlush(any());
    }

    @Test void existingCurrentLifecycleRejectsBeforeAReservationIsCreated() {
        EInvoiceSubmission existing = mock(EInvoiceSubmission.class);
        when(existing.getInvoiceNumber()).thenReturn("EFT2026000000001");
        when(submissions.findFirstByOrganizationIdAndSaleIdAndStatusNotInOrderByCreatedAtDesc(
                organizationId, saleId, EInvoiceSaleIssuanceReservationService.TERMINAL_STATUSES))
                .thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.reserve(saleId))
                .isInstanceOf(EInvoiceConfigurationConflictException.class);
        verify(reservations, never()).saveAndFlush(any());
    }

    @Test void anExistingPreProviderReservationRejectsASecondRequest() {
        when(reservations.existsById(saleId)).thenReturn(true);

        assertThatThrownBy(() -> service.reserve(saleId))
                .isInstanceOf(EInvoiceConfigurationConflictException.class);
        verify(reservations, never()).saveAndFlush(any());
    }

    @Test void organizationOwnershipAndSaleEligibilityAreCheckedWhileTheSaleIsLocked() {
        Organization other = mock(Organization.class);
        when(other.getId()).thenReturn(UUID.randomUUID());
        when(sale.getOrganization()).thenReturn(other);
        assertThatThrownBy(() -> service.reserve(saleId)).isInstanceOf(EInvoiceResourceNotFoundException.class);
        verifyNoInteractions(submissions, reservations);

        reset(submissions, reservations);
        Organization sameOrganization = mockOrganization(organizationId);
        when(sale.getOrganization()).thenReturn(sameOrganization);
        when(sale.getStatus()).thenReturn(SaleStatus.DRAFT);
        assertThatThrownBy(() -> service.reserve(saleId)).isInstanceOf(EInvoiceInvalidRequestException.class);
        verifyNoInteractions(submissions, reservations);
    }

    @Test void aDifferentTokenCannotReleaseAnotherRequestsReservation() {
        UUID ownedToken = UUID.randomUUID();
        UUID otherToken = UUID.randomUUID();
        when(reservations.findBySaleIdAndOrganizationIdAndReservationToken(saleId, organizationId, otherToken))
                .thenReturn(Optional.empty());

        service.release(saleId, otherToken);

        verify(reservations, never()).delete(any());
        verify(reservations, never()).deleteById(any());
        assertThat(ownedToken).isNotEqualTo(otherToken);
    }

    @Test void theOwningTokenCanReleaseItsOwnPreProviderReservation() {
        UUID token = UUID.randomUUID();
        EInvoiceSaleIssuanceReservation reservation =
                new EInvoiceSaleIssuanceReservation(saleId, organizationId, token);
        when(reservations.findBySaleIdAndOrganizationIdAndReservationToken(saleId, organizationId, token))
                .thenReturn(Optional.of(reservation));

        service.release(saleId, token);

        verify(reservations).delete(reservation);
    }

    private static Organization mockOrganization(UUID id) {
        Organization organization = mock(Organization.class);
        when(organization.getId()).thenReturn(id);
        return organization;
    }
}
