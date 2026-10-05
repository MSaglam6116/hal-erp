package com.halerp.backend.einvoice.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.AuditAction;
import com.halerp.backend.audit.domain.AuditEntityType;
import com.halerp.backend.einvoice.domain.EInvoiceAccount;
import com.halerp.backend.einvoice.domain.EInvoiceDocumentType;
import com.halerp.backend.einvoice.domain.EInvoiceSubmission;
import com.halerp.backend.einvoice.domain.EInvoiceSubmissionStatus;
import com.halerp.backend.einvoice.persistence.EInvoiceSaleIssuanceReservationRepository;
import com.halerp.backend.einvoice.persistence.EInvoiceSubmissionRepository;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.sale.domain.Sale;
import com.halerp.backend.sale.persistence.SaleRepository;
import com.halerp.backend.shared.security.CurrentUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class EInvoiceArchiveCancellationWriterTests {
    private final EInvoiceSubmissionRepository submissions = mock(EInvoiceSubmissionRepository.class);
    private final EInvoiceSaleIssuanceReservationRepository issuanceReservations =
            mock(EInvoiceSaleIssuanceReservationRepository.class);
    private final SaleRepository sales = mock(SaleRepository.class);
    private final CurrentUser currentUser = mock(CurrentUser.class);
    private final AuditService audit = mock(AuditService.class);
    private final com.halerp.backend.einvoice.persistence.EInvoiceAccountRepository accounts =
            mock(com.halerp.backend.einvoice.persistence.EInvoiceAccountRepository.class);
    private final EInvoiceSubmissionWriter writer = new EInvoiceSubmissionWriter(
            submissions, issuanceReservations, sales, currentUser, audit, mock(SaleInvoicePreviewService.class), accounts, mock(com.halerp.backend.organization.persistence.CompanyRepository.class));
    private final UUID organizationId = UUID.randomUUID();
    private final UUID submissionId = UUID.randomUUID();
    private final UUID saleId = UUID.randomUUID();
    private Organization organization;
    private EInvoiceAccount account;
    private Sale sale;

    @BeforeEach void setUp() {
        organization = mock(Organization.class);
        account = mock(EInvoiceAccount.class);
        sale = mock(Sale.class);
        when(currentUser.organizationId()).thenReturn(organizationId);
        when(organization.getId()).thenReturn(organizationId);
        when(account.getOrganization()).thenReturn(organization);
        when(sale.getOrganization()).thenReturn(organization);
        when(sales.findByIdForUpdate(saleId)).thenReturn(Optional.of(sale));
        when(accounts.belongsToSaleCompany(any(), eq(saleId), eq(organizationId))).thenReturn(true);
    }

    @Test void validPreflightUsesSaleThenSubmissionLockAndPersistsOwnedClaim() {
        EInvoiceSubmission submission = successfulArchive();
        arrangeLocks(submission);

        EInvoiceSubmissionWriter.CancellationClaim claim = writer.reserveCancellation(submissionId, "  reason  ");

        assertThat(claim.submissionId()).isEqualTo(submissionId);
        assertThat(claim.reason()).isEqualTo("reason");
        assertThat(submission.getStatus()).isEqualTo(EInvoiceSubmissionStatus.CANCELLATION_PENDING);
        assertThat(submission.getCancellationToken()).isEqualTo(claim.token());
        InOrder order = inOrder(submissions, sales);
        order.verify(submissions).findSaleIdentityByIdAndOrganizationId(submissionId, organizationId);
        order.verify(sales).findByIdForUpdate(saleId);
        order.verify(submissions).findByIdForUpdate(submissionId, organizationId);
        verify(audit).record(organizationId, null, AuditEntityType.EINVOICE_SUBMISSION, submissionId,
                AuditAction.UPDATE, Map.of("status", EInvoiceSubmissionStatus.CANCELLATION_PENDING));
    }

    @Test void nonSuccessfulAndAlreadyCancelledSubmissionsFailBeforeAClaimCanBeCreated() {
        EInvoiceSubmission pending = archive();
        arrangeLocks(pending);
        assertThatThrownBy(() -> writer.reserveCancellation(submissionId, "reason"))
                .isInstanceOf(EInvoiceConfigurationConflictException.class);

        reset(submissions, sales, audit);
        when(sales.findByIdForUpdate(saleId)).thenReturn(Optional.of(sale));
        EInvoiceSubmission cancelled = successfulArchive();
        UUID token = UUID.randomUUID();
        cancelled.reserveCancellation(Instant.now(), "reason", token);
        cancelled.completeCancellation(Instant.now(), token);
        arrangeLocks(cancelled);
        assertThatThrownBy(() -> writer.reserveCancellation(submissionId, "reason"))
                .isInstanceOf(EInvoiceConfigurationConflictException.class);

        verify(audit, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test void missingDocumentIdentityAndForeignOwnershipFailClosed() {
        EInvoiceSubmission missingIdentity = successfulArchive();
        ReflectionTestUtils.setField(missingIdentity, "invoiceUuid", null);
        arrangeLocks(missingIdentity);
        assertThatThrownBy(() -> writer.reserveCancellation(submissionId, "reason"))
                .isInstanceOf(EInvoiceConfigurationConflictException.class);

        reset(submissions, sales, audit);
        Organization foreign = mock(Organization.class);
        when(foreign.getId()).thenReturn(UUID.randomUUID());
        when(account.getOrganization()).thenReturn(foreign);
        when(sales.findByIdForUpdate(saleId)).thenReturn(Optional.of(sale));
        EInvoiceSubmission wrongOwner = successfulArchive();
        arrangeLocks(wrongOwner);
        assertThatThrownBy(() -> writer.reserveCancellation(submissionId, "reason"))
                .isInstanceOf(EInvoiceResourceNotFoundException.class);

        verify(audit, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test void foreignOrMissingSubmissionIdentityIsHiddenBeforeAnyLockOrMutation() {
        when(submissions.findSaleIdentityByIdAndOrganizationId(submissionId, organizationId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> writer.reserveCancellation(submissionId, "reason"))
                .isInstanceOf(EInvoiceResourceNotFoundException.class);

        verifyNoInteractions(sales, audit);
        verify(submissions, never()).findByIdForUpdate(any(), any());
        verify(submissions, never()).saveAndFlush(any());
    }

    @Test void anotherCompanySenderCannotAcquireCancellationOwnership() {
        var submission=successfulArchive();arrangeLocks(submission);
        when(accounts.belongsToSaleCompany(any(),eq(saleId),eq(organizationId))).thenReturn(false);
        assertThatThrownBy(()->writer.reserveCancellation(submissionId,"reason"))
                .isInstanceOf(EInvoiceInvalidRequestException.class);
        assertThat(submission.getStatus()).isEqualTo(EInvoiceSubmissionStatus.SUCCESS);
        assertThat(submission.getCancellationToken()).isNull();
        verify(audit,never()).record(any(),any(),any(),any(),any(),any());
    }
    @Test void competingClaimCannotReserveOrReachAnotherLifecycle() {
        EInvoiceSubmission submission = successfulArchive();
        arrangeLocks(submission);
        EInvoiceSubmissionWriter.CancellationClaim winner = writer.reserveCancellation(submissionId, "reason");

        assertThatThrownBy(() -> writer.reserveCancellation(submissionId, "reason"))
                .isInstanceOf(EInvoiceConfigurationConflictException.class);
        assertThat(submission.getCancellationToken()).isEqualTo(winner.token());
        verify(submissions, times(1)).saveAndFlush(submission);
    }

    @Test void aDifferentTokenCannotReleaseOrFinalizeTheClaim() {
        EInvoiceSubmission submission = successfulArchive();
        arrangeLocks(submission);
        EInvoiceSubmissionWriter.CancellationClaim claim = writer.reserveCancellation(submissionId, "reason");

        assertThatThrownBy(() -> writer.releaseCancellation(submissionId, UUID.randomUUID()))
                .isInstanceOf(EInvoiceConfigurationConflictException.class);
        assertThatThrownBy(() -> writer.recordCancellation(submissionId, UUID.randomUUID()))
                .isInstanceOf(EInvoiceConfigurationConflictException.class);
        assertThat(submission.getStatus()).isEqualTo(EInvoiceSubmissionStatus.CANCELLATION_PENDING);
        assertThat(submission.getCancellationToken()).isEqualTo(claim.token());
    }

    @Test void explicitRejectionReopensSuccessButUncertainEvidenceKeepsTheClaim() {
        EInvoiceSubmission rejected = successfulArchive();
        arrangeLocks(rejected);
        EInvoiceSubmissionWriter.CancellationClaim rejectedClaim = writer.reserveCancellation(submissionId, "reason");
        writer.recordCancellationRejected(submissionId, rejectedClaim.token(), "BUSINESS_ERROR", "rejected");
        assertThat(rejected.getStatus()).isEqualTo(EInvoiceSubmissionStatus.SUCCESS);
        assertThat(rejected.getCancellationToken()).isNull();

        reset(submissions, sales, audit);
        when(sales.findByIdForUpdate(saleId)).thenReturn(Optional.of(sale));
        EInvoiceSubmission uncertain = successfulArchive();
        arrangeLocks(uncertain);
        EInvoiceSubmissionWriter.CancellationClaim uncertainClaim =
                writer.reserveCancellation(submissionId, "reason");
        writer.recordCancellationUncertain(submissionId, uncertainClaim.token(),
                "MALFORMED_RESPONSE", "uncertain");
        assertThat(uncertain.getStatus()).isEqualTo(EInvoiceSubmissionStatus.CANCELLATION_PENDING);
        assertThat(uncertain.getCancellationToken()).isEqualTo(uncertainClaim.token());

        assertThatThrownBy(() -> writer.recordCancellationUncertain(submissionId, uncertainClaim.token(),
                "MALFORMED_RESPONSE", "<soap>raw response</soap>"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid e-document provider failure evidence");
        assertThat(uncertain.getStatus()).isEqualTo(EInvoiceSubmissionStatus.CANCELLATION_PENDING);
    }

    private void arrangeLocks(EInvoiceSubmission submission) {
        EInvoiceSubmissionRepository.SubmissionSaleIdentity identity =
                mock(EInvoiceSubmissionRepository.SubmissionSaleIdentity.class);
        when(identity.getId()).thenReturn(submissionId);
        when(identity.getSaleId()).thenReturn(saleId);
        when(submissions.findSaleIdentityByIdAndOrganizationId(submissionId, organizationId))
                .thenReturn(Optional.of(identity));
        when(submissions.findByIdForUpdate(submissionId, organizationId)).thenReturn(Optional.of(submission));
        when(submissions.findFirstByOrganizationIdAndSaleIdAndStatusNotInOrderByCreatedAtDesc(
                organizationId, saleId, EInvoiceSaleIssuanceReservationService.TERMINAL_STATUSES))
                .thenReturn(Optional.of(submission));
        when(submissions.saveAndFlush(submission)).thenReturn(submission);
    }

    private EInvoiceSubmission successfulArchive() {
        EInvoiceSubmission submission = archive();
        submission.recordSendAttempt(true, Instant.now(), null, null, "web-key");
        return submission;
    }

    private EInvoiceSubmission archive() {
        EInvoiceSubmission submission = new EInvoiceSubmission(organization, account, EInvoiceDocumentType.EARSIV,
                saleId, "EAR2026000000001", "b3f1c2f0-1111-2222-3333-444455556666",
                "2222222222", null);
        ReflectionTestUtils.setField(submission, "id", submissionId);
        return submission;
    }
}
