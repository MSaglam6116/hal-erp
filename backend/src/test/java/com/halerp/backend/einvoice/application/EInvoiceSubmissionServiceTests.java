package com.halerp.backend.einvoice.application;

import com.halerp.backend.einvoice.api.dto.CreateEInvoiceSubmissionRequest;
import com.halerp.backend.einvoice.api.dto.EInvoiceSubmissionResponse;
import com.halerp.backend.einvoice.application.port.EInvoiceProviderAuthentication;
import com.halerp.backend.einvoice.application.port.EInvoiceProviderException;
import com.halerp.backend.einvoice.application.port.EInvoiceProviderPort;
import com.halerp.backend.einvoice.domain.EInvoiceAccount;
import com.halerp.backend.einvoice.domain.EInvoiceSubmission;
import com.halerp.backend.einvoice.domain.EInvoiceSubmissionStatus;
import com.halerp.backend.einvoice.integration.security.EInvoiceCredentialVault;
import com.halerp.backend.einvoice.integration.security.EInvoiceCredentials;
import com.halerp.backend.einvoice.persistence.EInvoiceAccountRepository;
import com.halerp.backend.einvoice.persistence.EInvoiceSubmissionRepository;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.shared.security.CurrentUser;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class EInvoiceSubmissionServiceTests {
    private final EInvoiceAccountRepository accountRepository = mock(EInvoiceAccountRepository.class);
    private final EInvoiceSubmissionRepository submissionRepository = mock(EInvoiceSubmissionRepository.class);
    private final EInvoiceCredentialVault vault = mock(EInvoiceCredentialVault.class);
    private final EInvoiceProviderPort provider = mock(EInvoiceProviderPort.class);
    private final EInvoiceSubmissionWriter writer = mock(EInvoiceSubmissionWriter.class);
    private final EInvoiceSaleIssuanceReservationService reservationService =
            mock(EInvoiceSaleIssuanceReservationService.class);
    private final EInvoiceDocumentIdentityValidator identityValidator = new EInvoiceDocumentIdentityValidator();
    private final CurrentUser currentUser = mock(CurrentUser.class);
    private final EInvoiceSubmissionService service = new EInvoiceSubmissionService(
            accountRepository, submissionRepository, vault, provider, writer, reservationService,
            identityValidator, currentUser);

    private final UUID organizationId = UUID.randomUUID();
    private final UUID accountId = UUID.randomUUID();
    private final UUID submissionId = UUID.randomUUID();

    @Test void rejectsSendingThroughADisabledAccount() {
        when(currentUser.organizationId()).thenReturn(organizationId);
        EInvoiceAccount account = mock(EInvoiceAccount.class);
        when(account.isEnabled()).thenReturn(false);
        when(accountRepository.findByIdAndOrganizationId(accountId, organizationId)).thenReturn(Optional.of(account));

        assertThatThrownBy(() -> service.create(request()))
                .isInstanceOf(EInvoiceInvalidRequestException.class);
        verifyNoInteractions(provider, writer);
    }

    @Test void successfulSendRecordsAcceptedAttemptWithoutTheServiceHandlingSessionsItself() {
        when(currentUser.organizationId()).thenReturn(organizationId);
        EInvoiceAccount account = enabledAccount();
        when(accountRepository.findByIdAndOrganizationId(accountId, organizationId)).thenReturn(Optional.of(account));
        EInvoiceSubmission submission = mock(EInvoiceSubmission.class);
        when(submission.getId()).thenReturn(submissionId);
        when(writer.createPending(eq(account), eq(com.halerp.backend.einvoice.domain.EInvoiceDocumentType.EFATURA),
                any(), any(), any(), any())).thenReturn(submission);
        EInvoiceCredentials credentials = new EInvoiceCredentials("user", "pass");
        when(vault.open(any())).thenReturn(credentials);
        EInvoiceSubmissionResponse expected = mock(EInvoiceSubmissionResponse.class);
        when(writer.recordSendAttempt(submissionId, true, null, null, null)).thenReturn(expected);

        EInvoiceSubmissionResponse response = service.create(request());

        assertThat(response).isSameAs(expected);
        verify(provider).sendInvoice(argThat(authentication ->
                        authentication.accountId().equals(accountId)
                                && authentication.organizationId().equals(organizationId)
                                && authentication.credentialVersion() == 1
                                && authentication.credentials().equals(credentials)), argThat(command ->
                command.senderVkn().equals("4840847211") && command.receiverVkn().equals("2222222222")
                        && command.invoiceId().equals("IZI2026000000001")));
        verify(provider, never()).login(any());
        verify(writer).recordSendAttempt(submissionId, true, null, null, null);
    }

    @Test void providerFailureIsRecordedAsRetryWaitInsteadOfThrowing() {
        when(currentUser.organizationId()).thenReturn(organizationId);
        EInvoiceAccount account = enabledAccount();
        when(accountRepository.findByIdAndOrganizationId(accountId, organizationId)).thenReturn(Optional.of(account));
        EInvoiceSubmission submission = mock(EInvoiceSubmission.class);
        when(submission.getId()).thenReturn(submissionId);
        when(writer.createPending(eq(account), eq(com.halerp.backend.einvoice.domain.EInvoiceDocumentType.EFATURA),
                any(), any(), any(), any())).thenReturn(submission);
        when(vault.open(any())).thenReturn(new EInvoiceCredentials("user", "pass"));
        EInvoiceProviderException failure = new EInvoiceProviderException(
                EInvoiceProviderException.FailureCategory.HTTP_ERROR, "connection refused");
        doThrow(failure).when(provider).sendInvoice(any(), any());
        EInvoiceSubmissionResponse expected = mock(EInvoiceSubmissionResponse.class);
        when(writer.recordSendAttempt(submissionId, false, "HTTP_ERROR", "connection refused", null)).thenReturn(expected);

        EInvoiceSubmissionResponse response = service.create(request());

        assertThat(response).isSameAs(expected);
    }

    @Test void malformedProviderEvidenceRecordsRetryWaitWithoutFalseAcceptanceOrPayloadLeakage() {
        when(currentUser.organizationId()).thenReturn(organizationId);
        EInvoiceAccount account = enabledAccount();
        when(accountRepository.findByIdAndOrganizationId(accountId, organizationId)).thenReturn(Optional.of(account));
        EInvoiceSubmission submission = mock(EInvoiceSubmission.class);
        when(submission.getId()).thenReturn(submissionId);
        when(writer.createPending(eq(account), eq(com.halerp.backend.einvoice.domain.EInvoiceDocumentType.EFATURA),
                any(), any(), any(), any())).thenReturn(submission);
        when(vault.open(any())).thenReturn(new EInvoiceCredentials("user", "pass"));
        EInvoiceProviderException malformed = new EInvoiceProviderException(
                EInvoiceProviderException.FailureCategory.MALFORMED_RESPONSE,
                "Izibiz response lacked required acceptance evidence");
        doThrow(malformed).when(provider).sendInvoice(any(), any());
        EInvoiceSubmissionResponse expected = mock(EInvoiceSubmissionResponse.class);
        when(writer.recordSendAttempt(submissionId, false, "MALFORMED_RESPONSE",
                "Izibiz response lacked required acceptance evidence", null)).thenReturn(expected);

        assertThat(service.create(request())).isSameAs(expected);

        verify(writer, never()).recordSendAttempt(submissionId, true, null, null, null);
        verify(writer).recordSendAttempt(submissionId, false, "MALFORMED_RESPONSE",
                "Izibiz response lacked required acceptance evidence", null);
    }

    @Test void malformedStatusEvidenceCannotUpdateAuthoritativeLocalStatus() {
        EInvoiceAccount account = enabledAccount();
        EInvoiceSubmission submission = mock(EInvoiceSubmission.class);
        when(currentUser.organizationId()).thenReturn(organizationId);
        when(submission.getAccount()).thenReturn(account);
        when(submission.getDocumentType()).thenReturn(
                com.halerp.backend.einvoice.domain.EInvoiceDocumentType.EFATURA);
        when(submission.getInvoiceNumber()).thenReturn("EFT2026000000001");
        when(submission.getInvoiceUuid()).thenReturn("b3f1c2f0-1111-2222-3333-444455556666");
        when(submissionRepository.findByIdAndOrganizationId(submissionId, organizationId))
                .thenReturn(Optional.of(submission));
        when(vault.open(any())).thenReturn(new EInvoiceCredentials("user", "pass"));
        when(provider.getInvoiceStatus(any(), any(), any())).thenThrow(new EInvoiceProviderException(
                EInvoiceProviderException.FailureCategory.MALFORMED_RESPONSE,
                "Izibiz status response was incomplete"));

        assertThatThrownBy(() -> service.refreshStatus(submissionId))
                .isInstanceOf(EInvoiceProviderException.class)
                .hasMessage("Izibiz status response was incomplete");

        verify(writer, never()).recordStatus(any(), any(), any(), any());
    }

    @Test void reservedEfaturaFinalizesOwnershipBeforeTheProviderSend() {
        EInvoiceAccount account = enabledAccount();
        UUID saleId = UUID.randomUUID();
        UUID token = UUID.randomUUID();
        EInvoiceSubmission submission = mock(EInvoiceSubmission.class);
        when(submission.getId()).thenReturn(submissionId);
        when(vault.open(any())).thenReturn(new EInvoiceCredentials("user", "pass"));
        when(writer.createPendingReserved(account,
                com.halerp.backend.einvoice.domain.EInvoiceDocumentType.EFATURA, saleId, token,
                "EFT2026000000001", "b3f1c2f0-1111-2222-3333-444455556666",
                "2222222222", "urn:mail:receiver", efaturaContent()))
                .thenReturn(submission);
        EInvoiceSubmissionResponse expected = mock(EInvoiceSubmissionResponse.class);
        when(writer.recordSendAttempt(submissionId, true, null, null, null)).thenReturn(expected);

        EInvoiceSubmissionResponse result = service.issueReserved(account,
                com.halerp.backend.einvoice.domain.EInvoiceDocumentType.EFATURA, saleId, token,
                "2222222222", "urn:mail:receiver", efaturaContent());

        assertThat(result).isSameAs(expected);
        InOrder order = inOrder(writer, provider);
        order.verify(writer).createPendingReserved(account,
                com.halerp.backend.einvoice.domain.EInvoiceDocumentType.EFATURA, saleId, token,
                "EFT2026000000001", "b3f1c2f0-1111-2222-3333-444455556666",
                "2222222222", "urn:mail:receiver", efaturaContent());
        order.verify(provider).sendInvoice(any(), any());
    }

    @Test void reservedEarsivUsesTheSameOwnershipBoundaryAndArchiveProviderPath() {
        EInvoiceAccount account = enabledAccount();
        UUID saleId = UUID.randomUUID();
        UUID token = UUID.randomUUID();
        EInvoiceSubmission submission = mock(EInvoiceSubmission.class);
        when(submission.getId()).thenReturn(submissionId);
        when(vault.open(any())).thenReturn(new EInvoiceCredentials("user", "pass"));
        when(writer.createPendingReserved(account,
                com.halerp.backend.einvoice.domain.EInvoiceDocumentType.EARSIV, saleId, token,
                "EAR2026000000001", "b3f1c2f0-1111-2222-3333-444455556666",
                "2222222222", null, earsivContent())).thenReturn(submission);
        when(provider.sendArchiveInvoice(any(), any())).thenReturn(
                new EInvoiceProviderPort.ArchiveSendResult("EAR2026000000001", "web-key"));
        EInvoiceSubmissionResponse expected = mock(EInvoiceSubmissionResponse.class);
        when(writer.recordSendAttempt(submissionId, true, null, null, "web-key")).thenReturn(expected);

        assertThat(service.issueReserved(account, com.halerp.backend.einvoice.domain.EInvoiceDocumentType.EARSIV,
                saleId, token, "2222222222", null, earsivContent())).isSameAs(expected);
        verify(provider).sendArchiveInvoice(any(), any());
        verify(provider, never()).sendInvoice(any(), any());
    }

    @Test void reservationOwnershipFailureMakesNoProviderCallOrSendAttempt() {
        EInvoiceAccount account = enabledAccount();
        UUID saleId = UUID.randomUUID();
        UUID token = UUID.randomUUID();
        when(vault.open(any())).thenReturn(new EInvoiceCredentials("user", "pass"));
        when(writer.createPendingReserved(eq(account), any(), eq(saleId), eq(token), any(), any(), any(), any(), any()))
                .thenThrow(new EInvoiceConfigurationConflictException("not owner"));

        assertThatThrownBy(() -> service.issueReserved(account,
                com.halerp.backend.einvoice.domain.EInvoiceDocumentType.EFATURA, saleId, token,
                "2222222222", "urn:mail:receiver", efaturaContent()))
                .isInstanceOf(EInvoiceConfigurationConflictException.class);

        verifyNoInteractions(provider);
        verify(writer, never()).recordSendAttempt(any(), anyBoolean(), any(), any(), any());
        verify(reservationService).release(saleId, token);
    }

    @Test void localAuthenticationFailureReleasesOwnedReservationBeforePendingCreation() {
        EInvoiceAccount account = enabledAccount();
        UUID saleId = UUID.randomUUID();
        UUID token = UUID.randomUUID();
        when(vault.open(any())).thenThrow(new IllegalStateException("synthetic local failure"));

        assertThatThrownBy(() -> service.issueReserved(account,
                com.halerp.backend.einvoice.domain.EInvoiceDocumentType.EFATURA, saleId, token,
                "2222222222", "urn:mail:receiver", efaturaContent()))
                .isInstanceOf(IllegalStateException.class);

        verify(reservationService).release(saleId, token);
        verifyNoInteractions(provider);
        verify(writer, never()).createPendingReserved(any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test void uncertainProviderFailureAfterPendingFinalizationDoesNotReleaseTheLifecycle() {
        EInvoiceAccount account = enabledAccount();
        UUID saleId = UUID.randomUUID();
        UUID token = UUID.randomUUID();
        EInvoiceSubmission submission = mock(EInvoiceSubmission.class);
        when(submission.getId()).thenReturn(submissionId);
        when(vault.open(any())).thenReturn(new EInvoiceCredentials("user", "pass"));
        when(writer.createPendingReserved(eq(account), any(), eq(saleId), eq(token), any(), any(), any(), any(), any()))
                .thenReturn(submission);
        doThrow(new IllegalStateException("synthetic unknown outcome")).when(provider).sendInvoice(any(), any());

        assertThatThrownBy(() -> service.issueReserved(account,
                com.halerp.backend.einvoice.domain.EInvoiceDocumentType.EFATURA, saleId, token,
                "2222222222", "urn:mail:receiver", efaturaContent()))
                .isInstanceOf(IllegalStateException.class);

        verify(provider).sendInvoice(any(), any());
        verify(reservationService, never()).release(any(), any());
        verify(writer, never()).recordSendAttempt(any(), anyBoolean(), any(), any(), any());
    }

    @Test void mismatchedSaleReceiverIsRejectedBeforePendingPersistenceOrProviderSend() {
        EInvoiceAccount account = enabledAccount();
        UUID saleId = UUID.randomUUID();
        UUID token = UUID.randomUUID();
        byte[] otherCustomersDocument = EInvoiceTestDocumentFactory.invoice(
                "EFT2026000000001", "b3f1c2f0-1111-2222-3333-444455556666", "TEMELFATURA",
                "4840847211", "9999999999", "urn:mail:receiver");

        assertThatThrownBy(() -> service.issueReserved(account,
                com.halerp.backend.einvoice.domain.EInvoiceDocumentType.EFATURA, saleId, token,
                "2222222222", "urn:mail:receiver", otherCustomersDocument))
                .isInstanceOf(EInvoiceInvalidRequestException.class);

        verify(reservationService).release(saleId, token);
        verifyNoInteractions(provider);
        verify(writer, never()).createPendingReserved(any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test void mismatchedReceiverAliasIsRejectedBeforePendingPersistenceOrProviderSend() {
        EInvoiceAccount account = enabledAccount();
        UUID saleId = UUID.randomUUID();
        UUID token = UUID.randomUUID();
        byte[] wrongMailbox = EInvoiceTestDocumentFactory.invoice(
                "EFT2026000000001", "b3f1c2f0-1111-2222-3333-444455556666", "TEMELFATURA",
                "4840847211", "2222222222", "urn:mail:other");

        assertThatThrownBy(() -> service.issueReserved(account,
                com.halerp.backend.einvoice.domain.EInvoiceDocumentType.EFATURA, saleId, token,
                "2222222222", "urn:mail:receiver", wrongMailbox))
                .isInstanceOf(EInvoiceInvalidRequestException.class);

        verify(reservationService).release(saleId, token);
        verifyNoInteractions(provider);
        verifyNoInteractions(writer);
    }

    @Test void archiveResponseForAnotherInvoiceCannotBePersistedAsAccepted() {
        EInvoiceAccount account = enabledAccount();
        UUID saleId = UUID.randomUUID();
        UUID token = UUID.randomUUID();
        EInvoiceSubmission submission = mock(EInvoiceSubmission.class);
        when(submission.getId()).thenReturn(submissionId);
        when(vault.open(any())).thenReturn(new EInvoiceCredentials("user", "pass"));
        when(writer.createPendingReserved(account,
                com.halerp.backend.einvoice.domain.EInvoiceDocumentType.EARSIV, saleId, token,
                "EAR2026000000001", "b3f1c2f0-1111-2222-3333-444455556666", "2222222222", null, earsivContent()))
                .thenReturn(submission);
        when(provider.sendArchiveInvoice(any(), any())).thenReturn(
                new EInvoiceProviderPort.ArchiveSendResult("EAR2026000000999", "web-key"));
        EInvoiceSubmissionResponse retryWait = mock(EInvoiceSubmissionResponse.class);
        when(writer.recordSendAttempt(submissionId, false, "MALFORMED_RESPONSE",
                "E-document provider archive response did not match the submitted invoice identity", null))
                .thenReturn(retryWait);

        assertThat(service.issueReserved(account, com.halerp.backend.einvoice.domain.EInvoiceDocumentType.EARSIV,
                saleId, token, "2222222222", null, earsivContent())).isSameAs(retryWait);

        verify(writer, never()).recordSendAttempt(submissionId, true, null, null, "web-key");
        verify(reservationService, never()).release(any(), any());
    }

    @Test void foreignOrganizationCannotSelectAnAccountForStandaloneIssuance() {
        when(currentUser.organizationId()).thenReturn(organizationId);
        when(accountRepository.findByIdAndOrganizationId(accountId, organizationId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(request()))
                .isInstanceOf(EInvoiceResourceNotFoundException.class);

        verifyNoInteractions(provider, writer);
    }

    @Test void validArchiveCancellationClaimsBeforeProviderAndFinalizesAfterValidatedSuccess() {
        EInvoiceAccount account = enabledAccount();
        UUID token = UUID.randomUUID();
        String reason = "Müşteri talebi";
        var claim = cancellationClaim(account, token, reason);
        EInvoiceSubmissionResponse expected = mock(EInvoiceSubmissionResponse.class);
        when(writer.reserveCancellation(submissionId, reason)).thenReturn(claim);
        when(vault.open(any())).thenReturn(new EInvoiceCredentials("user", "pass"));
        when(writer.recordCancellation(submissionId, token)).thenReturn(expected);

        assertThat(service.cancelArchiveInvoice(submissionId, reason)).isSameAs(expected);

        InOrder order = inOrder(writer, provider);
        order.verify(writer).reserveCancellation(submissionId, reason);
        order.verify(provider).cancelArchiveInvoice(any(), eq(claim.invoiceUuid()),
                eq(claim.invoiceNumber()), eq(reason));
        order.verify(writer).recordCancellation(submissionId, token);
    }

    @Test void failedAuthoritativePreflightMakesNoProviderCall() {
        when(writer.reserveCancellation(submissionId, "reason"))
                .thenThrow(new EInvoiceConfigurationConflictException("not cancellable"));

        assertThatThrownBy(() -> service.cancelArchiveInvoice(submissionId, "reason"))
                .isInstanceOf(EInvoiceConfigurationConflictException.class);

        verifyNoInteractions(provider, vault);
    }

    @Test void localPreparationFailureReleasesOnlyTheOwnedCancellationClaim() {
        EInvoiceAccount account = enabledAccount();
        UUID token = UUID.randomUUID();
        when(writer.reserveCancellation(submissionId, "reason"))
                .thenReturn(cancellationClaim(account, token, "reason"));
        when(vault.open(any())).thenThrow(new IllegalStateException("local credential failure"));

        assertThatThrownBy(() -> service.cancelArchiveInvoice(submissionId, "reason"))
                .isInstanceOf(IllegalStateException.class);

        verify(writer).releaseCancellation(submissionId, token);
        verifyNoInteractions(provider);
    }

    @Test void explicitProviderRejectionReleasesClaimWithoutRecordingCancellation() {
        EInvoiceAccount account = enabledAccount();
        UUID token = UUID.randomUUID();
        when(writer.reserveCancellation(submissionId, "reason"))
                .thenReturn(cancellationClaim(account, token, "reason"));
        when(vault.open(any())).thenReturn(new EInvoiceCredentials("user", "pass"));
        EInvoiceProviderException rejected = new EInvoiceProviderException(
                EInvoiceProviderException.FailureCategory.BUSINESS_ERROR, "provider rejected cancellation");
        doThrow(rejected).when(provider).cancelArchiveInvoice(any(), any(), any(), any());

        assertThatThrownBy(() -> service.cancelArchiveInvoice(submissionId, "reason")).isSameAs(rejected);

        verify(writer).recordCancellationRejected(submissionId, token,
                "BUSINESS_ERROR", "provider rejected cancellation");
        verify(writer, never()).recordCancellation(any(), any());
    }

    @Test void malformedOrUncertainProviderOutcomeRetainsTheClaimAndCannotRecordSuccess() {
        EInvoiceAccount account = enabledAccount();
        UUID token = UUID.randomUUID();
        when(writer.reserveCancellation(submissionId, "reason"))
                .thenReturn(cancellationClaim(account, token, "reason"));
        when(vault.open(any())).thenReturn(new EInvoiceCredentials("user", "pass"));
        EInvoiceProviderException malformed = new EInvoiceProviderException(
                EInvoiceProviderException.FailureCategory.MALFORMED_RESPONSE,
                "Malformed Izibiz cancellation response");
        doThrow(malformed).when(provider).cancelArchiveInvoice(any(), any(), any(), any());

        assertThatThrownBy(() -> service.cancelArchiveInvoice(submissionId, "reason")).isSameAs(malformed);

        verify(writer).recordCancellationUncertain(submissionId, token,
                "MALFORMED_RESPONSE", "Malformed Izibiz cancellation response");
        verify(writer, never()).recordCancellation(any(), any());
        verify(writer, never()).releaseCancellation(any(), any());
    }

    @Test void reasonAtMaximumIsPassedUnchangedAndReasonAboveMaximumFailsBeforePreflight() {
        EInvoiceAccount account = enabledAccount();
        UUID token = UUID.randomUUID();
        String maximum = "İ".repeat(300);
        when(writer.reserveCancellation(submissionId, maximum))
                .thenReturn(cancellationClaim(account, token, maximum));
        when(vault.open(any())).thenReturn(new EInvoiceCredentials("user", "pass"));
        when(writer.recordCancellation(submissionId, token)).thenReturn(mock(EInvoiceSubmissionResponse.class));

        service.cancelArchiveInvoice(submissionId, maximum);
        verify(provider).cancelArchiveInvoice(any(), any(), any(), eq(maximum));

        clearInvocations(provider, writer, vault);
        assertThatThrownBy(() -> service.cancelArchiveInvoice(submissionId, maximum + "X"))
                .isInstanceOf(EInvoiceInvalidRequestException.class)
                .hasMessageContaining("300");
        verifyNoInteractions(provider, writer, vault);
    }

    private EInvoiceAccount enabledAccount() {
        EInvoiceAccount account = mock(EInvoiceAccount.class);
        Organization organization = mock(Organization.class);
        when(organization.getId()).thenReturn(organizationId);
        when(account.getId()).thenReturn(accountId);
        when(account.getOrganization()).thenReturn(organization);
        when(account.getCredentialVersion()).thenReturn(1L);
        when(account.isEnabled()).thenReturn(true);
        when(account.getSenderVkn()).thenReturn("4840847211");
        when(account.getSenderAlias()).thenReturn("urn:mail:defaultgb@izibiz.com.tr");
        return account;
    }
    private CreateEInvoiceSubmissionRequest request() {
        String content = Base64.getEncoder().encodeToString(EInvoiceTestDocumentFactory.invoice(
                "IZI2026000000001", "b3f1c2f0-1111-2222-3333-444455556666", "TEMELFATURA",
                "4840847211", "2222222222", "urn:mail:receiver@izibiz.com.tr"));
        return new CreateEInvoiceSubmissionRequest(accountId, "IZI2026000000001",
                "b3f1c2f0-1111-2222-3333-444455556666", "2222222222", "urn:mail:receiver@izibiz.com.tr", content);
    }
    private EInvoiceSubmissionWriter.CancellationClaim cancellationClaim(EInvoiceAccount account, UUID token,
                                                                          String reason) {
        return new EInvoiceSubmissionWriter.CancellationClaim(submissionId, token, account,
                "b3f1c2f0-1111-2222-3333-444455556666", "EAR2026000000001", reason);
    }

    private static byte[] efaturaContent() {
        return EInvoiceTestDocumentFactory.invoice("EFT2026000000001",
                "b3f1c2f0-1111-2222-3333-444455556666", "TEMELFATURA",
                "4840847211", "2222222222", "urn:mail:receiver");
    }

    private static byte[] earsivContent() {
        return EInvoiceTestDocumentFactory.invoice("EAR2026000000001",
                "b3f1c2f0-1111-2222-3333-444455556666", "EARSIVFATURA",
                "4840847211", "2222222222", null);
    }
}
