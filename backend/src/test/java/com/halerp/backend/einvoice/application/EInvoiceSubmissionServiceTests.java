package com.halerp.backend.einvoice.application;

import com.halerp.backend.einvoice.api.dto.CreateEInvoiceSubmissionRequest;
import com.halerp.backend.einvoice.api.dto.EInvoiceSubmissionResponse;
import com.halerp.backend.einvoice.application.port.EInvoiceProviderAuthentication;
import com.halerp.backend.einvoice.application.port.EInvoiceProviderPort;
import com.halerp.backend.einvoice.domain.EInvoiceAccount;
import com.halerp.backend.einvoice.domain.EInvoiceSubmission;
import com.halerp.backend.einvoice.domain.EInvoiceSubmissionStatus;
import com.halerp.backend.einvoice.integration.security.EInvoiceCredentialVault;
import com.halerp.backend.einvoice.integration.security.EInvoiceCredentials;
import com.halerp.backend.einvoice.integration.soap.IzibizFailureCategory;
import com.halerp.backend.einvoice.integration.soap.IzibizIntegrationException;
import com.halerp.backend.einvoice.persistence.EInvoiceAccountRepository;
import com.halerp.backend.einvoice.persistence.EInvoiceSubmissionRepository;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.shared.security.CurrentUser;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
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
    private final CurrentUser currentUser = mock(CurrentUser.class);
    private final EInvoiceSubmissionService service = new EInvoiceSubmissionService(
            accountRepository, submissionRepository, vault, provider, writer, currentUser);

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
                isNull(), any(), any(), any(), any())).thenReturn(submission);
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
                isNull(), any(), any(), any(), any())).thenReturn(submission);
        when(vault.open(any())).thenReturn(new EInvoiceCredentials("user", "pass"));
        IzibizIntegrationException failure = new IzibizIntegrationException(
                IzibizFailureCategory.HTTP_ERROR, "connection refused");
        doThrow(failure).when(provider).sendInvoice(any(), any());
        EInvoiceSubmissionResponse expected = mock(EInvoiceSubmissionResponse.class);
        when(writer.recordSendAttempt(submissionId, false, "HTTP_ERROR", "connection refused", null)).thenReturn(expected);

        EInvoiceSubmissionResponse response = service.create(request());

        assertThat(response).isSameAs(expected);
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
        String content = Base64.getEncoder().encodeToString("<Invoice/>".getBytes(StandardCharsets.UTF_8));
        return new CreateEInvoiceSubmissionRequest(accountId, "IZI2026000000001",
                "b3f1c2f0-1111-2222-3333-444455556666", "2222222222", "urn:mail:receiver@izibiz.com.tr", content);
    }
}
