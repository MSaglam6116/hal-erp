package com.halerp.backend.einvoice.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.AuditAction;
import com.halerp.backend.audit.domain.AuditEntityType;
import com.halerp.backend.einvoice.api.dto.EInvoiceSubmissionResponse;
import com.halerp.backend.einvoice.domain.EInvoiceAccount;
import com.halerp.backend.einvoice.domain.EInvoiceDocumentType;
import com.halerp.backend.einvoice.domain.EInvoiceSubmission;
import com.halerp.backend.einvoice.persistence.EInvoiceSubmissionRepository;
import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class EInvoiceSubmissionWriter {
    private final EInvoiceSubmissionRepository repository;
    private final CurrentUser currentUser;
    private final AuditService auditService;
    public EInvoiceSubmissionWriter(EInvoiceSubmissionRepository repository, CurrentUser currentUser,
                                    AuditService auditService) {
        this.repository = repository; this.currentUser = currentUser; this.auditService = auditService;
    }

    @Transactional
    public EInvoiceSubmission createPending(EInvoiceAccount account, EInvoiceDocumentType documentType, UUID saleId,
                                            String invoiceNumber, String invoiceUuid, String receiverVkn,
                                            String receiverAlias) {
        UUID organizationId = currentUser.organizationId();
        if (repository.existsByOrganizationIdAndInvoiceNumber(organizationId, invoiceNumber)) {
            throw new EInvoiceConfigurationConflictException(
                    "An e-Invoice submission with this invoice number already exists");
        }
        EInvoiceSubmission submission = new EInvoiceSubmission(currentUser.organization(), account, documentType,
                saleId, invoiceNumber, invoiceUuid, receiverVkn, receiverAlias);
        try { submission = repository.saveAndFlush(submission); }
        catch (DataIntegrityViolationException exception) {
            throw new EInvoiceConfigurationConflictException(
                    "An e-Invoice submission with this invoice number already exists");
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
        EInvoiceSubmission submission = repository.findByIdForUpdate(submissionId, organizationId)
                .orElseThrow(EInvoiceResourceNotFoundException::new);
        submission.recordSendAttempt(accepted, Instant.now(), errorCategory, errorMessage, webKey);
        repository.save(submission);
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
        EInvoiceSubmission submission = repository.findByIdForUpdate(submissionId, organizationId)
                .orElseThrow(EInvoiceResourceNotFoundException::new);
        submission.recordStatus(Instant.now(), statusCode, statusDescription, webKey);
        repository.save(submission);
        auditService.record(organizationId, null, AuditEntityType.EINVOICE_SUBMISSION, submissionId,
                AuditAction.VERIFY, Map.of("status", submission.getStatus(),
                        "statusCode", statusCode == null ? "" : statusCode));
        return toResponse(submission);
    }

    @Transactional
    public EInvoiceSubmissionResponse recordCancellation(UUID submissionId, String reason) {
        UUID organizationId = currentUser.organizationId();
        EInvoiceSubmission submission = repository.findByIdForUpdate(submissionId, organizationId)
                .orElseThrow(EInvoiceResourceNotFoundException::new);
        submission.cancel(Instant.now(), reason);
        repository.save(submission);
        auditService.record(organizationId, null, AuditEntityType.EINVOICE_SUBMISSION, submissionId,
                AuditAction.CANCEL, Map.of("reason", reason == null ? "" : reason));
        return toResponse(submission);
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
