package com.halerp.backend.einvoice.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.AuditAction;
import com.halerp.backend.audit.domain.AuditEntityType;
import com.halerp.backend.audit.domain.AuditEvent;
import com.halerp.backend.audit.persistence.AuditEventRepository;
import com.halerp.backend.einvoice.domain.EInvoiceAccount;
import com.halerp.backend.einvoice.domain.EInvoiceDocumentType;
import com.halerp.backend.einvoice.domain.EInvoiceSubmission;
import com.halerp.backend.einvoice.persistence.EInvoiceSubmissionRepository;
import com.halerp.backend.einvoice.persistence.EInvoiceSaleIssuanceReservationRepository;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.sale.persistence.SaleRepository;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Real writer-to-audit contract, with mocked persistence and no provider/application context. */
class EInvoiceSubmissionWriterAuditTests {
    private final EInvoiceSubmissionRepository submissions = mock(EInvoiceSubmissionRepository.class);
    private final EInvoiceSaleIssuanceReservationRepository reservations =
            mock(EInvoiceSaleIssuanceReservationRepository.class);
    private final SaleRepository sales = mock(SaleRepository.class);
    private final AuditEventRepository events = mock(AuditEventRepository.class);
    private final CurrentUser currentUser = mock(CurrentUser.class);
    private final EntityManager entityManager = mock(EntityManager.class);
    private final Organization organization = mock(Organization.class);
    private final EInvoiceAccount account = mock(EInvoiceAccount.class);
    private final UUID organizationId = UUID.randomUUID();
    private final UUID actorId = UUID.randomUUID();
    private final UUID submissionId = UUID.randomUUID();
    private final EInvoiceSubmissionWriter writer = new EInvoiceSubmissionWriter(submissions, reservations, sales,
            currentUser, new AuditService(events, currentUser, entityManager), mock(SaleInvoicePreviewService.class), mock(com.halerp.backend.einvoice.persistence.EInvoiceAccountRepository.class), mock(com.halerp.backend.organization.persistence.CompanyRepository.class));

    @BeforeEach void setUp() {
        when(currentUser.organizationId()).thenReturn(organizationId);
        when(currentUser.organization()).thenReturn(organization);
        when(currentUser.userId()).thenReturn(actorId);
        when(organization.getId()).thenReturn(organizationId);
        when(account.getId()).thenReturn(UUID.randomUUID());
        when(account.getOrganization()).thenReturn(organization);
        when(entityManager.getReference(Organization.class, organizationId)).thenReturn(organization);
        when(entityManager.getReference(AppUser.class, actorId)).thenReturn(mock(AppUser.class));
        when(submissions.saveAndFlush(any(EInvoiceSubmission.class))).thenAnswer(invocation -> {
            EInvoiceSubmission submission = invocation.getArgument(0);
            ReflectionTestUtils.setField(submission, "id", submissionId);
            return submission;
        });
    }

    @Test void pendingCreationAuditsOnlyIdentityForBothDocumentTypes() {
        for (EInvoiceDocumentType type : EInvoiceDocumentType.values()) {
            writer.createPending(account, type, "IZI2026000000001",
                    UUID.randomUUID().toString(), "2222222222", "urn:mail:fixture");
        }

        List<AuditEvent> recorded = capturedEvents(2);
        for (int i = 0; i < recorded.size(); i++) {
            assertEvent(recorded.get(i), AuditAction.CREATE, Map.of("invoiceNumber", "IZI2026000000001",
                    "documentType", EInvoiceDocumentType.values()[i].name()));
        }
    }

    @Test void acceptedSendAuditsOnlyStatusAndCount() {
        submission(EInvoiceDocumentType.EFATURA);
        writer.recordSendAttempt(submissionId, true, null, null, "synthetic-web-key");

        assertEvent(capturedEvents(1).getFirst(), AuditAction.UPDATE,
                Map.of("status", "PROCESSING", "attemptCount", 1));
    }

    @Test void rejectedSendAuditsOnlyBoundedCategoryNotDiagnosticOrDocument() {
        submission(EInvoiceDocumentType.EFATURA);
        writer.recordSendAttempt(submissionId, false, "HTTP_ERROR",
                "synthetic bearer and <Invoice>fixture document</Invoice>", "synthetic-web-key");

        assertEvent(capturedEvents(1).getFirst(), AuditAction.UPDATE,
                Map.of("status", "RETRY_WAIT", "attemptCount", 1, "failureCategory", "HTTP_ERROR"));
    }

    @Test void refreshAuditsOnlyStatusAndOptionalShortCode() {
        submission(EInvoiceDocumentType.EFATURA);
        writer.recordStatus(submissionId, "1300", "synthetic provider body <Invoice/>", "synthetic-web-key");
        writer.recordStatus(submissionId, null, "synthetic secret diagnostic", null);

        List<AuditEvent> recorded = capturedEvents(2);
        assertEvent(recorded.getFirst(), AuditAction.VERIFY, Map.of("status", "SUCCESS", "statusCode", "1300"));
        assertEvent(recorded.getLast(), AuditAction.VERIFY, Map.of("status", "SUCCESS", "statusCode", ""));
    }

    @Test void archiveCancellationAuditsOnlyTheBoundedSafeReason() {
        EInvoiceSubmission submission = submission(EInvoiceDocumentType.EARSIV);
        submission.recordSendAttempt(true, Instant.now(), null, null, "synthetic-web-key");
        String reason = "İ".repeat(300);
        EInvoiceSubmissionWriter.CancellationClaim claim = writer.reserveCancellation(submissionId, reason);
        writer.recordCancellation(submissionId, claim.token());

        List<AuditEvent> recorded = capturedEvents(2);
        assertEvent(recorded.getFirst(), AuditAction.UPDATE, Map.of("status", "CANCELLATION_PENDING"));
        assertEvent(recorded.getLast(), AuditAction.CANCEL, Map.of("reason", reason));
    }

    @Test void cancellationDoesNotSilentlyTruncateAnOversizedReason() {
        EInvoiceSubmission submission = submission(EInvoiceDocumentType.EARSIV);
        submission.recordSendAttempt(true, Instant.now(), null, null, null);

        assertThatThrownBy(() -> writer.reserveCancellation(submissionId, "X".repeat(301)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("300");
        verifyNoInteractions(events);
    }

    @Test void rejectsUnsafeOrUnboundedFailureCategoryBeforePersistence() {
        for (String category : List.of("A".repeat(61), "<Invoice/>", "HTTP ERROR", "HTTP\u0000ERROR")) {
            assertThatThrownBy(() -> writer.recordSendAttempt(submissionId, false, category, "fixture", null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("Invalid e-invoice audit failure category")
                    .hasMessageNotContaining(category);
        }
        verifyNoInteractions(submissions, events);
    }

    @Test void acceptsFailureCategoryAtItsExistingStorageBound() {
        submission(EInvoiceDocumentType.EFATURA);
        String category = "A".repeat(60);
        writer.recordSendAttempt(submissionId, false, category, "synthetic diagnostic", null);

        assertEvent(capturedEvents(1).getFirst(), AuditAction.UPDATE,
                Map.of("status", "RETRY_WAIT", "attemptCount", 1, "failureCategory", category));
    }

    private EInvoiceSubmission submission(EInvoiceDocumentType type) {
        EInvoiceSubmission submission = new EInvoiceSubmission(organization, account, type, null,
                "IZI2026000000001", UUID.randomUUID().toString(), "2222222222", "urn:mail:fixture");
        ReflectionTestUtils.setField(submission, "id", submissionId);
        when(submissions.findByIdAndOrganizationId(submissionId, organizationId)).thenReturn(Optional.of(submission));
        EInvoiceSubmissionRepository.SubmissionSaleIdentity identity =
                mock(EInvoiceSubmissionRepository.SubmissionSaleIdentity.class);
        when(identity.getId()).thenReturn(submissionId);
        when(identity.getSaleId()).thenReturn(submission.getSaleId());
        when(submissions.findSaleIdentityByIdAndOrganizationId(submissionId, organizationId))
                .thenReturn(Optional.of(identity));
        when(submissions.findByIdForUpdate(submissionId, organizationId)).thenReturn(Optional.of(submission));
        return submission;
    }

    private List<AuditEvent> capturedEvents(int count) {
        ArgumentCaptor<AuditEvent> captured = ArgumentCaptor.forClass(AuditEvent.class);
        verify(events, times(count)).save(captured.capture());
        return captured.getAllValues();
    }

    private void assertEvent(AuditEvent event, AuditAction action, Map<String, Object> metadata) {
        assertThat(event.getOrganization()).isSameAs(organization);
        assertThat(event.getEntityType()).isEqualTo(AuditEntityType.EINVOICE_SUBMISSION);
        assertThat(event.getEntityId()).isEqualTo(submissionId);
        assertThat(event.getAction()).isEqualTo(action);
        assertThat(event.getMetadata()).containsExactlyInAnyOrderEntriesOf(metadata);
    }
}
