package com.halerp.backend.einvoice.application;

import com.halerp.backend.einvoice.api.dto.CreateEInvoiceSubmissionRequest;
import com.halerp.backend.einvoice.api.dto.EInvoiceSubmissionResponse;
import com.halerp.backend.einvoice.application.port.EInvoiceProviderAuthentication;
import com.halerp.backend.einvoice.application.port.EInvoiceProviderException;
import com.halerp.backend.einvoice.application.port.EInvoiceProviderPort;
import com.halerp.backend.einvoice.domain.EInvoiceAccount;
import com.halerp.backend.einvoice.domain.EInvoiceDocumentType;
import com.halerp.backend.einvoice.domain.EInvoiceCancellationReason;
import com.halerp.backend.einvoice.domain.EInvoiceSubmission;
import com.halerp.backend.einvoice.integration.security.EInvoiceCredentialVault;
import com.halerp.backend.einvoice.persistence.EInvoiceAccountRepository;
import com.halerp.backend.einvoice.persistence.EInvoiceSubmissionRepository;
import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Base64;
import java.util.List;
import java.util.UUID;

@Service
public class EInvoiceSubmissionService {
    private final EInvoiceAccountRepository accountRepository;
    private final EInvoiceSubmissionRepository submissionRepository;
    private final EInvoiceCredentialVault vault;
    private final EInvoiceProviderPort provider;
    private final EInvoiceSubmissionWriter writer;
    private final EInvoiceSaleIssuanceReservationService reservationService;
    private final EInvoiceDocumentIdentityValidator identityValidator;
    private final CurrentUser currentUser;
    public EInvoiceSubmissionService(EInvoiceAccountRepository accountRepository,
                                     EInvoiceSubmissionRepository submissionRepository,
                                     EInvoiceCredentialVault vault, EInvoiceProviderPort provider,
                                     EInvoiceSubmissionWriter writer,
                                     EInvoiceSaleIssuanceReservationService reservationService,
                                     EInvoiceDocumentIdentityValidator identityValidator,
                                     CurrentUser currentUser) {
        this.accountRepository = accountRepository;
        this.submissionRepository = submissionRepository;
        this.vault = vault;
        this.provider = provider;
        this.writer = writer;
        this.reservationService = reservationService;
        this.identityValidator = identityValidator;
        this.currentUser = currentUser;
    }

    /** The standalone Izibiz-test-page flow: always e-Fatura, never linked to a Sale. */
    public EInvoiceSubmissionResponse create(CreateEInvoiceSubmissionRequest request) {
        EInvoiceAccount account = accountRepository.findByIdAndOrganizationId(request.accountId(), currentUser.organizationId())
                .orElseThrow(EInvoiceResourceNotFoundException::new);
        if (!account.isEnabled()) {
            throw new EInvoiceInvalidRequestException("E-Invoice account is disabled");
        }
        byte[] content;
        try { content = Base64.getDecoder().decode(request.contentBase64()); }
        catch (IllegalArgumentException exception) {
            throw new EInvoiceInvalidRequestException("Invoice content must be valid Base64");
        }
        EInvoiceDocumentIdentityValidator.ValidatedIdentity identity = identityValidator.validate(content,
                new EInvoiceDocumentIdentityValidator.ExpectedIdentity(EInvoiceDocumentType.EFATURA,
                        account.getSenderVkn(), request.receiverVkn(), request.receiverAlias(),
                        request.invoiceNumber(), request.invoiceUuid()));
        EInvoiceProviderAuthentication authentication = authentication(account);
        EInvoiceSubmission submission = writer.createPending(account, EInvoiceDocumentType.EFATURA,
                identity.invoiceNumber(), identity.invoiceUuid(), request.receiverVkn(), request.receiverAlias());
        return send(authentication, account, submission, EInvoiceDocumentType.EFATURA,
                identity.invoiceNumber(), identity.invoiceUuid(), request.receiverVkn(), request.receiverAlias(), content);
    }

    /**
     * Shared by the standalone test flow above and {@code SaleEInvoiceIssuanceService}. {@code content}
     * is the caller-supplied UBL-TR invoice XML/zip; this service does not generate it.
     */
    public EInvoiceSubmissionResponse issueReserved(EInvoiceAccount account, EInvoiceDocumentType documentType,
                                                     UUID saleId, UUID reservationToken, String receiverVkn,
                                                     String receiverAlias, byte[] content) {
        EInvoiceProviderAuthentication authentication;
        EInvoiceSubmission submission;
        EInvoiceDocumentIdentityValidator.ValidatedIdentity identity;
        try {
            identity = identityValidator.validate(content,
                    new EInvoiceDocumentIdentityValidator.ExpectedIdentity(documentType, account.getSenderVkn(),
                            receiverVkn, receiverAlias, null, null));
            authentication = authentication(account);
            submission = writer.createPendingReserved(account, documentType, saleId,
                    reservationToken, identity.invoiceNumber(), identity.invoiceUuid(), receiverVkn, receiverAlias, content);
        } catch (RuntimeException exception) {
            reservationService.release(saleId, reservationToken);
            throw exception;
        }
        return send(authentication, account, submission, documentType, identity.invoiceNumber(),
                identity.invoiceUuid(), receiverVkn, receiverAlias, content);
    }

    private EInvoiceSubmissionResponse send(EInvoiceProviderAuthentication authentication,
                                            EInvoiceAccount account,
                                            EInvoiceSubmission submission,
                                            EInvoiceDocumentType documentType, String invoiceNumber,
                                            String invoiceUuid, String receiverVkn, String receiverAlias,
                                            byte[] content) {
        try {
            if (documentType == EInvoiceDocumentType.EFATURA) {
                provider.sendInvoice(authentication, new EInvoiceProviderPort.SendInvoiceCommand(
                        account.getSenderVkn(), account.getSenderAlias(), receiverVkn, receiverAlias,
                        invoiceNumber, invoiceUuid, content));
                return writer.recordSendAttempt(submission.getId(), true, null, null, null);
            }
            EInvoiceProviderPort.ArchiveSendResult result = provider.sendArchiveInvoice(authentication, content);
            if (result == null || !invoiceNumber.equals(result.invoiceId())) {
                throw new EInvoiceProviderException(
                        EInvoiceProviderException.FailureCategory.MALFORMED_RESPONSE,
                        "E-document provider archive response did not match the submitted invoice identity");
            }
            return writer.recordSendAttempt(submission.getId(), true, null, null, result.webKey());
        } catch (EInvoiceProviderException exception) {
            return writer.recordSendAttempt(submission.getId(), false,
                    exception.failureCategory().name(), exception.getMessage(), null);
        }
    }

    public EInvoiceSubmissionResponse refreshStatus(UUID submissionId) {
        EInvoiceSubmission submission = get(submissionId);
        EInvoiceAccount account = submission.getAccount();
        EInvoiceProviderAuthentication authentication = authentication(account);
        if (submission.getDocumentType() == EInvoiceDocumentType.EFATURA) {
            EInvoiceProviderPort.InvoiceStatus status = provider.getInvoiceStatus(authentication,
                    submission.getInvoiceNumber(), submission.getInvoiceUuid());
            return writer.recordStatus(submissionId, status.gibStatusCode(), status.gibStatusDescription(), null);
        }
        EInvoiceProviderPort.ArchiveStatus status = provider.getArchiveInvoiceStatus(authentication,
                submission.getInvoiceNumber(), submission.getInvoiceUuid());
        return writer.recordStatus(submissionId, status.status(), status.statusDescription(), status.webKey());
    }

    public List<EInvoiceProviderPort.InvoiceRecord> fetchInvoice(UUID submissionId) {
        EInvoiceSubmission submission = get(submissionId);
        if (submission.getDocumentType() != EInvoiceDocumentType.EFATURA) {
            throw new EInvoiceInvalidRequestException(
                    "e-Arşiv faturaları GetInvoice ile değil, WEB_KEY üzerinden görüntülenir");
        }
        EInvoiceAccount account = submission.getAccount();
        return provider.getInvoice(authentication(account), submission.getInvoiceNumber(), submission.getInvoiceUuid());
    }

    public EInvoiceSubmissionResponse cancelArchiveInvoice(UUID submissionId, String reason) {
        String normalizedReason;
        try {
            normalizedReason = EInvoiceCancellationReason.normalize(reason);
        } catch (IllegalArgumentException exception) {
            throw new EInvoiceInvalidRequestException(exception.getMessage());
        }
        EInvoiceSubmissionWriter.CancellationClaim claim =
                writer.reserveCancellation(submissionId, normalizedReason);
        EInvoiceProviderAuthentication authentication;
        try {
            authentication = authentication(claim.account());
        } catch (RuntimeException exception) {
            writer.releaseCancellation(submissionId, claim.token());
            throw exception;
        }
        try {
            provider.cancelArchiveInvoice(authentication, claim.invoiceUuid(), claim.invoiceNumber(), claim.reason());
        } catch (EInvoiceProviderException exception) {
            if (exception.failureCategory() == EInvoiceProviderException.FailureCategory.BUSINESS_ERROR) {
                writer.recordCancellationRejected(submissionId, claim.token(),
                        exception.failureCategory().name(), exception.getMessage());
            } else {
                writer.recordCancellationUncertain(submissionId, claim.token(),
                        exception.failureCategory().name(), exception.getMessage());
            }
            throw exception;
        } catch (RuntimeException exception) {
            writer.recordCancellationUncertain(submissionId, claim.token(),
                    "PROVIDER_OUTCOME_UNCERTAIN", "E-document cancellation outcome is uncertain");
            throw exception;
        }
        return writer.recordCancellation(submissionId, claim.token());
    }

    @Transactional(readOnly = true)
    public List<EInvoiceSubmissionResponse> findAll() {
        return submissionRepository.findAllByOrganizationIdOrderByCreatedAtDesc(currentUser.organizationId()).stream()
                .map(EInvoiceSubmissionWriter::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public EInvoiceSubmissionResponse findById(UUID id) { return EInvoiceSubmissionWriter.toResponse(get(id)); }

    private EInvoiceSubmission get(UUID id) {
        EInvoiceSubmission submission = submissionRepository.findByIdAndOrganizationId(id, currentUser.organizationId())
                .orElseThrow(EInvoiceResourceNotFoundException::new);
        if (submission.getSaleId() != null && !accountRepository.belongsToSaleCompany(
                submission.getAccount().getId(), submission.getSaleId(), currentUser.organizationId())) {
            throw new EInvoiceInvalidRequestException("Gönderici hesabı satışın şirketine ait değil.");
        }
        return submission;
    }

    private EInvoiceProviderAuthentication authentication(EInvoiceAccount account) {
        boolean mock = provider instanceof com.halerp.backend.einvoice.integration.mock.MockEInvoiceAdapter;
        if (mock != "DEMO".equals(account.getEnvironmentProfile())) {
            throw new EInvoiceInvalidRequestException("Gönderici hesabı seçili sağlayıcıyla uyumlu değil.");
        }
        return EInvoiceProviderAuthentication.forAccount(account, vault.open(account.encryptedCredentials()));
    }
}
