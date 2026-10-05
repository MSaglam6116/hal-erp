package com.halerp.backend.einvoice.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.einvoice.domain.EInvoiceAccount;
import com.halerp.backend.einvoice.domain.EInvoiceDocumentType;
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
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class EInvoiceSubmissionWriterReservationTests {
    private final EInvoiceSubmissionRepository submissions = mock(EInvoiceSubmissionRepository.class);
    private final EInvoiceSaleIssuanceReservationRepository reservations =
            mock(EInvoiceSaleIssuanceReservationRepository.class);
    private final SaleRepository sales = mock(SaleRepository.class);
    private final CurrentUser currentUser = mock(CurrentUser.class);
    private final AuditService audit = mock(AuditService.class);
    private final SaleInvoicePreviewService preview = mock(SaleInvoicePreviewService.class);
    private final com.halerp.backend.einvoice.persistence.EInvoiceAccountRepository accounts = mock(com.halerp.backend.einvoice.persistence.EInvoiceAccountRepository.class);
    private final com.halerp.backend.organization.persistence.CompanyRepository companies=mock(com.halerp.backend.organization.persistence.CompanyRepository.class);
    private final EInvoiceSubmissionWriter writer =
            new EInvoiceSubmissionWriter(submissions, reservations, sales, currentUser, audit, preview, accounts, companies);
    private final UUID organizationId = UUID.randomUUID();
    private final UUID saleId = UUID.randomUUID();
    private final UUID token = UUID.randomUUID();
    private final Organization organization = mock(Organization.class);
    private final EInvoiceAccount account = mock(EInvoiceAccount.class);
    private final Sale sale = mock(Sale.class);
    private final EInvoiceSaleIssuanceReservation reservation =
            new EInvoiceSaleIssuanceReservation(saleId, organizationId, token);

    @BeforeEach void setUp() {
        when(currentUser.organizationId()).thenReturn(organizationId);
        when(currentUser.organization()).thenReturn(organization);
        when(organization.getId()).thenReturn(organizationId);
        when(account.getOrganization()).thenReturn(organization);
        when(sale.getOrganization()).thenReturn(organization);
        when(sale.getStatus()).thenReturn(SaleStatus.COMPLETED);
        var company=mock(com.halerp.backend.organization.domain.Company.class);
        when(company.getId()).thenReturn(UUID.randomUUID());
        when(company.getTaxNumber()).thenReturn("1234567890");
        when(sale.getCompany()).thenReturn(company);
        when(account.getId()).thenReturn(UUID.randomUUID());
        when(account.getSenderVkn()).thenReturn("1234567890");
        when(companies.findByIdForUpdate(company.getId())).thenReturn(Optional.of(company));
        when(accounts.findByIdForUpdate(account.getId(),organizationId)).thenReturn(Optional.of(account));
        when(preview.isMockMode()).thenReturn(true);
        when(preview.capture(eq(sale),any(),any(),any())).thenAnswer(call -> EInvoiceTestDocumentFactory.preview(
                saleId,call.getArgument(1),call.getArgument(2),call.getArgument(3)));
        when(accounts.findEligibleForCompany(organizationId,company.getId(),true)).thenReturn(java.util.List.of(account));
        when(sales.findByIdForUpdate(saleId)).thenReturn(Optional.of(sale));
        when(reservations.findBySaleIdAndOrganizationIdAndReservationToken(saleId, organizationId, token))
                .thenReturn(Optional.of(reservation));
        when(submissions.findFirstByOrganizationIdAndSaleIdAndStatusNotInOrderByCreatedAtDesc(
                organizationId, saleId, EInvoiceSaleIssuanceReservationService.TERMINAL_STATUSES))
                .thenReturn(Optional.empty());
        when(submissions.saveAndFlush(any(EInvoiceSubmission.class))).thenAnswer(invocation -> {
            EInvoiceSubmission submission = invocation.getArgument(0);
            ReflectionTestUtils.setField(submission, "id", UUID.randomUUID());
            return submission;
        });
    }

    @Test void owningReservationIsRequiredAndAtomicallyReplacedByThePendingSubmission() {
        EInvoiceSubmission submission = writer.createPendingReserved(account, EInvoiceDocumentType.EFATURA,
                saleId, token, "EFT2026000000001", "b3f1c2f0-1111-2222-3333-444455556666", "1234567890",
                "urn:mail:receiver@izibiz.com.tr", EInvoiceTestDocumentFactory.invoice("EFT2026000000001","b3f1c2f0-1111-2222-3333-444455556666","TEMELFATURA","1234567890","1234567890","urn:mail:receiver@izibiz.com.tr"));

        assertThat(submission.getSaleId()).isEqualTo(saleId);
        assertThat(submission.getStatus().name()).isEqualTo("PENDING");
        verify(submissions).saveAndFlush(submission);
        verify(reservations).delete(reservation);
        verify(audit).record(eq(organizationId), isNull(), any(), eq(submission.getId()), any(), any());
    }

    @Test void anotherTokenCannotCreateOrSendAReservedSaleSubmission() {
        UUID otherToken = UUID.randomUUID();

        assertThatThrownBy(() -> writer.createPendingReserved(account, EInvoiceDocumentType.EFATURA,
                saleId, otherToken, "EFT2026000000001", "b3f1c2f0-1111-2222-3333-444455556666", "1234567890",
                "urn:mail:receiver@izibiz.com.tr", EInvoiceTestDocumentFactory.invoice("EFT2026000000001","b3f1c2f0-1111-2222-3333-444455556666","TEMELFATURA","1234567890","1234567890","urn:mail:receiver@izibiz.com.tr")))
                .isInstanceOf(EInvoiceConfigurationConflictException.class);

        verify(submissions, never()).saveAndFlush(any());
        verify(reservations, never()).delete(any());
        verifyNoInteractions(audit);
    }

    @Test void organizationMismatchIsRejectedBeforeReservationOwnershipOrPersistence() {
        Organization other = mock(Organization.class);
        when(other.getId()).thenReturn(UUID.randomUUID());
        when(account.getOrganization()).thenReturn(other);

        assertThatThrownBy(() -> writer.createPendingReserved(account, EInvoiceDocumentType.EFATURA,
                saleId, token, "EFT2026000000001", "b3f1c2f0-1111-2222-3333-444455556666", "1234567890",
                "urn:mail:receiver@izibiz.com.tr", EInvoiceTestDocumentFactory.invoice("EFT2026000000001","b3f1c2f0-1111-2222-3333-444455556666","TEMELFATURA","1234567890","1234567890","urn:mail:receiver@izibiz.com.tr")))
                .isInstanceOf(EInvoiceResourceNotFoundException.class);

        verifyNoInteractions(sales, reservations, submissions, audit);
    }
}
