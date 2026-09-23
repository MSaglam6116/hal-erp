package com.halerp.backend.hks.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.AuditAction;
import com.halerp.backend.audit.domain.AuditEntityType;
import com.halerp.backend.hks.api.dto.*;
import com.halerp.backend.hks.domain.*;
import com.halerp.backend.hks.persistence.*;
import com.halerp.backend.sale.persistence.SaleItemRepository;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.EntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Read/inspection access to {@link HksRusumAssessment} records, and operator management of
 * {@link HksRusumNotificationTypeClassification} mappings. The initial calculation is always a side
 * effect of notification/allocation lifecycle events, handled by {@link HksRusumCalculationService};
 * the sole mutation this service itself authorizes is {@link #recompute}, an explicit, narrowly
 * scoped re-derivation of an existing NEEDS_REVIEW row.
 */
@Service
public class HksRusumAssessmentService {
    private final HksRusumAssessmentRepository assessments;
    private final HksRusumNotificationTypeClassificationRepository classifications;
    private final HksAccountRepository accounts;
    private final SaleItemRepository saleItems;
    private final HksKunyeAllocationRepository kunyeAllocations;
    private final HksNotificationRepository notifications;
    private final HksRusumCalculationService rusumCalculation;
    private final CurrentUser currentUser;
    private final EntityManager entityManager;
    private final AuditService auditService;

    public HksRusumAssessmentService(HksRusumAssessmentRepository assessments,
            HksRusumNotificationTypeClassificationRepository classifications, HksAccountRepository accounts,
            SaleItemRepository saleItems, HksKunyeAllocationRepository kunyeAllocations,
            HksNotificationRepository notifications, HksRusumCalculationService rusumCalculation,
            CurrentUser currentUser, EntityManager entityManager, AuditService auditService) {
        this.assessments = assessments;
        this.classifications = classifications;
        this.accounts = accounts;
        this.saleItems = saleItems;
        this.kunyeAllocations = kunyeAllocations;
        this.notifications = notifications;
        this.rusumCalculation = rusumCalculation;
        this.currentUser = currentUser;
        this.entityManager = entityManager;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public HksRusumAssessmentResponse get(UUID id) {
        return HksRusumAssessmentResponse.from(assessments.findByIdAndOrganizationId(id, currentUser.organizationId())
                .orElseThrow(HksResourceNotFoundException::new));
    }

    @Transactional(readOnly = true)
    public List<HksRusumAssessmentResponse> findAllBySaleItem(UUID saleItemId) {
        UUID organizationId = currentUser.organizationId();
        if (saleItems.findByIdAndSale_Organization_Id(saleItemId, organizationId).isEmpty()) throw new HksResourceNotFoundException();
        return assessments.findAllByOrganizationIdAndKunyeAllocation_SaleItem_IdOrderByCreatedAtDesc(organizationId, saleItemId)
                .stream().map(HksRusumAssessmentResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public HksRusumAssessmentResponse findByAllocation(UUID kunyeAllocationId) {
        return HksRusumAssessmentResponse.from(assessments.findByOrganizationIdAndKunyeAllocationId(
                currentUser.organizationId(), kunyeAllocationId).orElseThrow(HksResourceNotFoundException::new));
    }

    @Transactional(readOnly = true)
    public List<HksRusumAssessmentResponse> list() {
        return assessments.findAllByOrganizationIdOrderByCreatedAtDesc(currentUser.organizationId())
                .stream().map(HksRusumAssessmentResponse::from).toList();
    }

    @Transactional
    public HksRusumNotificationTypeClassificationResponse classify(UUID accountId,
            CreateHksRusumNotificationTypeClassificationRequest request) {
        UUID organizationId = currentUser.organizationId();
        HksAccount account = accounts.findByIdAndOrganizationId(accountId, organizationId)
                .orElseThrow(HksResourceNotFoundException::new);
        AppUser actor = entityManager.getReference(AppUser.class, currentUser.userId());
        HksRusumNotificationTypeClassification classification = new HksRusumNotificationTypeClassification(
                account.getOrganization(), account, request.referenceExternalId(), request.classification(),
                request.notes(), actor);
        try { classification = classifications.saveAndFlush(classification); }
        catch (DataIntegrityViolationException exception) {
            throw new HksConfigurationConflictException("This HKS bildirim type is already classified for this account");
        }
        auditService.record(organizationId, null, AuditEntityType.HKS_RUSUM_ASSESSMENT, classification.getId(),
                AuditAction.CREATE, Map.of("classification", classification.getClassification()));
        return HksRusumNotificationTypeClassificationResponse.from(classification);
    }

    @Transactional(readOnly = true)
    public List<HksRusumNotificationTypeClassificationResponse> listClassifications(UUID accountId) {
        UUID organizationId = currentUser.organizationId();
        if (accounts.findByIdAndOrganizationId(accountId, organizationId).isEmpty()) throw new HksResourceNotFoundException();
        return classifications.findAllByOrganizationIdAndAccountIdOrderByReferenceExternalIdAsc(organizationId, accountId)
                .stream().map(HksRusumNotificationTypeClassificationResponse::from).toList();
    }

    /**
     * Authorized (ORG_ADMIN, via the controller) reassessment of an allocation whose assessment is
     * NEEDS_REVIEW, now that the missing input (almost always a bildirim-type classification) is
     * believed to be available. Decrypts the underlying bildirim's payload only through
     * {@link HksRusumCalculationService#recompute}, which itself only calls the existing
     * {@code HksSubmissionPayloadVault} application service - the decrypted payload is never
     * returned from this method or exposed in its response.
     *
     * <p>The recomputation overwrites the row's NEEDS_REVIEW fields in place (see
     * {@code HksRusumAssessment#recalculateFromReview}), so the prior review reason is captured here,
     * before that happens, as a hash in the audit event - the audit trail, not a parallel row chain,
     * is where this recomputation's history lives.</p>
     */
    @Transactional
    public HksRusumAssessmentResponse recompute(UUID kunyeAllocationId) {
        UUID organizationId = currentUser.organizationId();
        HksKunyeAllocation allocation = kunyeAllocations.findByIdAndOrganizationId(kunyeAllocationId, organizationId)
                .orElseThrow(HksResourceNotFoundException::new);
        HksNotification notification = notifications.findByOrganizationIdAndSourceTypeAndSourceIdAndStatusNot(
                        organizationId, HksNotificationSourceType.SALE_KUNYE_ALLOCATION, kunyeAllocationId,
                        HksNotificationStatus.CANCELLED_BEFORE_SEND)
                .orElseThrow(() -> new HksInvalidRequestException(
                        "No active bildirim exists for this allocation to re-derive rüsum inputs from"));
        String priorReviewReason = assessments.findByOrganizationIdAndKunyeAllocationId(organizationId, kunyeAllocationId)
                .map(HksRusumAssessment::getReviewReason).orElse(null);
        HksRusumAssessment result = rusumCalculation.recompute(organizationId, allocation, notification);
        auditService.record(organizationId, allocation.getSaleItem().getSale().getBranch().getId(),
                AuditEntityType.HKS_RUSUM_ASSESSMENT, result.getId(), AuditAction.UPDATE,
                priorReviewReason == null ? Map.of("rusumOutcome", result.getOutcome())
                        : Map.of("rusumOutcome", result.getOutcome(), "reasonHash", HksNotificationService.hash(priorReviewReason)));
        return HksRusumAssessmentResponse.from(result);
    }
}
