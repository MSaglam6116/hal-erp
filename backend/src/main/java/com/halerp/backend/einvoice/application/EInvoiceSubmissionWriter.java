package com.halerp.backend.einvoice.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.AuditAction;
import com.halerp.backend.audit.domain.AuditEntityType;
import com.halerp.backend.einvoice.api.dto.EInvoiceSubmissionResponse;
import com.halerp.backend.einvoice.domain.EInvoiceAccount;
import com.halerp.backend.einvoice.domain.EInvoiceDocumentType;
import com.halerp.backend.einvoice.domain.EInvoiceSubmission;
import com.halerp.backend.einvoice.domain.EInvoiceSubmissionStatus;
import com.halerp.backend.einvoice.persistence.EInvoiceSaleIssuanceReservationRepository;
import com.halerp.backend.einvoice.persistence.EInvoiceSubmissionRepository;
import com.halerp.backend.einvoice.persistence.EInvoiceAccountRepository;
import com.halerp.backend.sale.domain.Sale;
import com.halerp.backend.sale.domain.SaleStatus;
import com.halerp.backend.sale.persistence.SaleRepository;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.shared.validation.InputRules;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class EInvoiceSubmissionWriter {
    public record CancellationClaim(UUID submissionId, UUID token, EInvoiceAccount account,
                                    String invoiceUuid, String invoiceNumber, String reason) {}

    private final EInvoiceSubmissionRepository repository;
    private final EInvoiceSaleIssuanceReservationRepository reservationRepository;
    private final SaleRepository saleRepository;
    private final CurrentUser currentUser;
    private final AuditService auditService;
    private final SaleInvoicePreviewService previewService;
    private final EInvoiceAccountRepository accounts;
    private final com.halerp.backend.organization.persistence.CompanyRepository companies;
    public EInvoiceSubmissionWriter(EInvoiceSubmissionRepository repository,
                                    EInvoiceSaleIssuanceReservationRepository reservationRepository,
                                    SaleRepository saleRepository, CurrentUser currentUser,
                                    AuditService auditService, SaleInvoicePreviewService previewService,
                                    EInvoiceAccountRepository accounts,
                                    com.halerp.backend.organization.persistence.CompanyRepository companies) {
        this.repository = repository;
        this.reservationRepository = reservationRepository;
        this.saleRepository = saleRepository;
        this.currentUser = currentUser;
        this.auditService = auditService;
        this.previewService = previewService;
        this.accounts = accounts;
        this.companies = companies;
    }

    @Transactional
    public EInvoiceSubmission createPending(EInvoiceAccount account, EInvoiceDocumentType documentType,
                                            String invoiceNumber, String invoiceUuid, String receiverVkn,
                                            String receiverAlias) {
        requireAccountOrganization(account);
        return persistPending(account, documentType, null, invoiceNumber, invoiceUuid, receiverVkn, receiverAlias);
    }

    @Transactional
    public EInvoiceSubmission createPendingReserved(EInvoiceAccount account, EInvoiceDocumentType documentType,
                                                    UUID saleId, UUID reservationToken, String invoiceNumber,
                                                    String invoiceUuid, String receiverVkn, String receiverAlias, byte[] content) {
        UUID organizationId = currentUser.organizationId();
        requireAccountOrganization(account);
        Sale sale = saleRepository.findByIdForUpdate(saleId)
                .orElseThrow(EInvoiceResourceNotFoundException::new);
        if (!sale.getOrganization().getId().equals(organizationId)) {
            throw new EInvoiceResourceNotFoundException();
        }
        if (sale.getStatus() != SaleStatus.COMPLETED) {
            throw new EInvoiceInvalidRequestException("Fatura yalnızca tamamlanmış bir satış için kesilebilir");
        }
        var company = companies.findByIdForUpdate(sale.getCompany().getId()).orElseThrow(EInvoiceResourceNotFoundException::new);
        account = accounts.findByIdForUpdate(account.getId(), organizationId).orElseThrow(EInvoiceResourceNotFoundException::new);
        if (company.getTaxNumber() == null || !company.getTaxNumber().equals(account.getSenderVkn())) {
            throw new EInvoiceInvalidRequestException("Gönderici hesabı satışın şirketine ait değil.");
        }
        var eligible = accounts.findEligibleForCompany(organizationId, sale.getCompany().getId(), previewService.isMockMode());
        if (eligible.size() != 1 || !eligible.getFirst().getId().equals(account.getId())) {
            throw new EInvoiceInvalidRequestException("Gönderici hesabının şirket sahipliği doğrulanamadı.");
        }
        new EInvoiceDocumentIdentityValidator().validate(content,
                new EInvoiceDocumentIdentityValidator.ExpectedIdentity(documentType, account.getSenderVkn(),
                        receiverVkn, receiverAlias, invoiceNumber, invoiceUuid));
        var reservation = reservationRepository.findBySaleIdAndOrganizationIdAndReservationToken(
                        saleId, organizationId, reservationToken)
                .orElseThrow(() -> new EInvoiceConfigurationConflictException(
                        "Bu satış için geçerli bir e-belge gönderim rezervasyonu bulunamadı"));
        repository.findFirstByOrganizationIdAndSaleIdAndStatusNotInOrderByCreatedAtDesc(
                        organizationId, saleId, EInvoiceSaleIssuanceReservationService.TERMINAL_STATUSES)
                .ifPresent(existing -> { throw EInvoiceSaleIssuanceReservationService
                        .currentSubmissionConflict(existing.getInvoiceNumber()); });

        var preview = previewService.capture(sale, documentType, invoiceNumber, invoiceUuid);
        if (preview == null) throw new EInvoiceConfigurationConflictException("Fatura görüntüsü oluşturulamadı.");
        if (!previewService.isMockMode()) preview = EInvoicePreviewDocumentReader.read(content, preview);
        EInvoiceSubmission submission = persistPending(account, documentType, saleId, invoiceNumber,
                invoiceUuid, receiverVkn, receiverAlias, preview);
        reservationRepository.delete(reservation);
        return submission;
    }

    private EInvoiceSubmission persistPending(EInvoiceAccount account, EInvoiceDocumentType documentType,
                                              UUID saleId, String invoiceNumber, String invoiceUuid,
                                              String receiverVkn, String receiverAlias) {
        return persistPending(account, documentType, saleId, invoiceNumber, invoiceUuid, receiverVkn, receiverAlias, null);
    }

    private EInvoiceSubmission persistPending(EInvoiceAccount account, EInvoiceDocumentType documentType,
                                              UUID saleId, String invoiceNumber, String invoiceUuid,
                                              String receiverVkn, String receiverAlias,
                                              com.halerp.backend.einvoice.api.dto.SaleInvoicePreviewResponse preview) {
        UUID organizationId = currentUser.organizationId();
        if (repository.existsByOrganizationIdAndInvoiceNumber(organizationId, invoiceNumber)) {
            throw new EInvoiceConfigurationConflictException(
                    "An e-Invoice submission with this invoice number already exists");
        }
        EInvoiceSubmission submission = new EInvoiceSubmission(currentUser.organization(), account, documentType,
                saleId, invoiceNumber, invoiceUuid, receiverVkn, receiverAlias);
        if (preview != null) submission.capturePreviewIntent(preview);
        try { submission = repository.saveAndFlush(submission); }
        catch (DataIntegrityViolationException exception) {
            throw new EInvoiceConfigurationConflictException(
                    "An e-Invoice submission with this invoice number or sale lifecycle already exists");
        }
        auditService.record(organizationId, null, AuditEntityType.EINVOICE_SUBMISSION, submission.getId(),
                AuditAction.CREATE, Map.of("invoiceNumber", submission.getInvoiceNumber(),
                        "documentType", submission.getDocumentType()));
        return submission;
    }

    @Transactional
    public EInvoiceSubmissionResponse recordSendAttempt(UUID submissionId, boolean accepted,
                                                        String errorCategory, String errorMessage, String webKey) {
        UUID organizationId = currentUser.organizationId();
        // Audit a bounded category code only, never the provider's diagnostic message or payload.
        if (errorCategory != null && (errorCategory.length() > 60
                || !errorCategory.matches("[A-Z][A-Z0-9_]*"))) {
            throw new IllegalArgumentException("Invalid e-invoice audit failure category");
        }
        EInvoiceSubmission submission = findForLifecycleUpdate(submissionId, organizationId);
        submission.recordSendAttempt(accepted, Instant.now(), errorCategory, errorMessage, webKey);
        try { repository.saveAndFlush(submission); }
        catch (DataIntegrityViolationException exception) {
            throw new EInvoiceConfigurationConflictException(
                    "Bu satış için başka bir güncel e-belge yaşam döngüsü mevcut");
        }
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("status", submission.getStatus());
        metadata.put("attemptCount", submission.getAttemptCount());
        if (errorCategory != null) metadata.put("failureCategory", errorCategory);
        auditService.record(organizationId, null, AuditEntityType.EINVOICE_SUBMISSION, submissionId,
                AuditAction.UPDATE, metadata);
        return toResponse(submission);
    }

    @Transactional
    public EInvoiceSubmissionResponse recordStatus(UUID submissionId, String statusCode, String statusDescription,
                                                   String webKey) {
        UUID organizationId = currentUser.organizationId();
        EInvoiceSubmission submission = findForLifecycleUpdate(submissionId, organizationId);
        submission.recordStatus(Instant.now(), statusCode, statusDescription, webKey);
        try { repository.saveAndFlush(submission); }
        catch (DataIntegrityViolationException exception) {
            throw new EInvoiceConfigurationConflictException(
                    "Bu satış için başka bir güncel e-belge yaşam döngüsü mevcut");
        }
        auditService.record(organizationId, null, AuditEntityType.EINVOICE_SUBMISSION, submissionId,
                AuditAction.VERIFY, Map.of("status", submission.getStatus(),
                        "statusCode", statusCode == null ? "" : statusCode));
        return toResponse(submission);
    }

    @Transactional
    public CancellationClaim reserveCancellation(UUID submissionId, String reason) {
        UUID organizationId = currentUser.organizationId();
        EInvoiceSubmission submission = findForLifecycleUpdate(submissionId, organizationId);
        if (submission.getDocumentType() != EInvoiceDocumentType.EARSIV) {
            throw new EInvoiceInvalidRequestException("e-Fatura iptali bu ekrandan desteklenmiyor");
        }
        if (submission.getStatus() != EInvoiceSubmissionStatus.SUCCESS) {
            throw new EInvoiceConfigurationConflictException(
                    "Yalnızca başarıyla arşivlenmiş bir e-Arşiv faturası iptal edilebilir");
        }
        if (submission.getInvoiceNumber() == null || submission.getInvoiceNumber().isBlank()
                || submission.getInvoiceUuid() == null || submission.getInvoiceUuid().isBlank()) {
            throw new EInvoiceConfigurationConflictException(
                    "E-Arşiv gönderiminde sağlayıcı belge kimliği eksik");
        }
        requireAccountOrganization(submission.getAccount());
        if (submission.getSaleId() != null) {
            if (!accounts.belongsToSaleCompany(submission.getAccount().getId(), submission.getSaleId(), organizationId)) {
                throw new EInvoiceInvalidRequestException("Gönderici hesabı satışın şirketine ait değil.");
            }
            repository.findFirstByOrganizationIdAndSaleIdAndStatusNotInOrderByCreatedAtDesc(
                            organizationId, submission.getSaleId(),
                            EInvoiceSaleIssuanceReservationService.TERMINAL_STATUSES)
                    .filter(current -> !current.getId().equals(submissionId))
                    .ifPresent(current -> { throw EInvoiceSaleIssuanceReservationService
                            .currentSubmissionConflict(current.getInvoiceNumber()); });
        }
        UUID token = UUID.randomUUID();
        submission.reserveCancellation(Instant.now(), reason, token);
        repository.saveAndFlush(submission);
        auditService.record(organizationId, null, AuditEntityType.EINVOICE_SUBMISSION, submissionId,
                AuditAction.UPDATE, Map.of("status", submission.getStatus()));
        return new CancellationClaim(submissionId, token, submission.getAccount(), submission.getInvoiceUuid(),
                submission.getInvoiceNumber(), submission.getCancellationReason());
    }

    @Transactional
    public void releaseCancellation(UUID submissionId, UUID token) {
        UUID organizationId = currentUser.organizationId();
        EInvoiceSubmission submission = findForLifecycleUpdate(submissionId, organizationId);
        try { submission.releaseCancellation(token); }
        catch (IllegalStateException exception) { throw cancellationOwnershipConflict(); }
        repository.saveAndFlush(submission);
        auditService.record(organizationId, null, AuditEntityType.EINVOICE_SUBMISSION, submissionId,
                AuditAction.UPDATE, Map.of("status", submission.getStatus()));
    }

    @Transactional
    public void recordCancellationRejected(UUID submissionId, UUID token,
                                           String errorCategory, String errorMessage) {
        recordCancellationFailure(submissionId, token, errorCategory, errorMessage, false);
    }

    @Transactional
    public void recordCancellationUncertain(UUID submissionId, UUID token,
                                            String errorCategory, String errorMessage) {
        recordCancellationFailure(submissionId, token, errorCategory, errorMessage, true);
    }

    private void recordCancellationFailure(UUID submissionId, UUID token, String errorCategory,
                                           String errorMessage, boolean uncertain) {
        validateProviderFailure(errorCategory, errorMessage);
        UUID organizationId = currentUser.organizationId();
        EInvoiceSubmission submission = findForLifecycleUpdate(submissionId, organizationId);
        try {
            if (uncertain) {
                submission.recordCancellationUncertain(Instant.now(), token, errorCategory, errorMessage);
            } else {
                submission.rejectCancellation(token, errorCategory, errorMessage);
            }
        } catch (IllegalStateException exception) {
            throw cancellationOwnershipConflict();
        }
        repository.saveAndFlush(submission);
        auditService.record(organizationId, null, AuditEntityType.EINVOICE_SUBMISSION, submissionId,
                AuditAction.UPDATE, Map.of("status", submission.getStatus(), "failureCategory", errorCategory));
    }

    @Transactional
    public EInvoiceSubmissionResponse recordCancellation(UUID submissionId, UUID token) {
        UUID organizationId = currentUser.organizationId();
        EInvoiceSubmission submission = findForLifecycleUpdate(submissionId, organizationId);
        try { submission.completeCancellation(Instant.now(), token); }
        catch (IllegalStateException exception) { throw cancellationOwnershipConflict(); }
        repository.saveAndFlush(submission);
        auditService.record(organizationId, null, AuditEntityType.EINVOICE_SUBMISSION, submissionId,
                AuditAction.CANCEL, Map.of("reason", submission.getCancellationReason()));
        return toResponse(submission);
    }

    private EInvoiceSubmission findForLifecycleUpdate(UUID submissionId, UUID organizationId) {
        EInvoiceSubmissionRepository.SubmissionSaleIdentity identity =
                repository.findSaleIdentityByIdAndOrganizationId(submissionId, organizationId)
                .orElseThrow(EInvoiceResourceNotFoundException::new);
        if (identity.getSaleId() != null) {
            Sale sale = saleRepository.findByIdForUpdate(identity.getSaleId())
                    .orElseThrow(EInvoiceResourceNotFoundException::new);
            if (!sale.getOrganization().getId().equals(organizationId)) {
                throw new EInvoiceResourceNotFoundException();
            }
        }
        return repository.findByIdForUpdate(submissionId, organizationId)
                .orElseThrow(EInvoiceResourceNotFoundException::new);
    }

    private static void validateProviderFailure(String category, String message) {
        if (category == null || category.length() > 60 || !category.matches("[A-Z][A-Z0-9_]*")
                || message == null || message.length() > 500 || !InputRules.isSafeText(message)) {
            throw new IllegalArgumentException("Invalid e-document provider failure evidence");
        }
    }

    private static EInvoiceConfigurationConflictException cancellationOwnershipConflict() {
        return new EInvoiceConfigurationConflictException(
                "E-Arşiv iptal rezervasyonu artık bu isteğe ait değil");
    }

    private void requireAccountOrganization(EInvoiceAccount account) {
        if (!account.getOrganization().getId().equals(currentUser.organizationId())) {
            throw new EInvoiceResourceNotFoundException();
        }
    }

    static EInvoiceSubmissionResponse toResponse(EInvoiceSubmission submission) {
        return new EInvoiceSubmissionResponse(submission.getId(), submission.getOrganization().getId(),
                submission.getAccount().getId(), submission.getDocumentType(), submission.getSaleId(),
                submission.getInvoiceNumber(), submission.getInvoiceUuid(), submission.getReceiverVkn(),
                submission.getReceiverAlias(), submission.getStatus(), submission.getGibStatusCode(),
                submission.getGibStatusDescription(), submission.getWebKey(), submission.getLastErrorCategory(),
                submission.getLastErrorMessage(), submission.getAttemptCount(), submission.getSentAt(),
                submission.getLastCheckedAt(), submission.getCreatedAt(), submission.getUpdatedAt());
    }
}
