package com.halerp.backend.hks.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.consignment.domain.ConsignmentReceipt;
import com.halerp.backend.consignment.persistence.ConsignmentReceiptRepository;
import com.halerp.backend.hks.api.dto.*;
import com.halerp.backend.hks.domain.*;
import com.halerp.backend.hks.integration.security.HksSubmissionPayloadVault;
import com.halerp.backend.hks.persistence.*;
import com.halerp.backend.organization.domain.Branch;
import com.halerp.backend.receiving.domain.GoodsReceipt;
import com.halerp.backend.receiving.persistence.GoodsReceiptRepository;
import com.halerp.backend.sale.domain.Sale;
import com.halerp.backend.sale.domain.SaleStatus;
import com.halerp.backend.sale.persistence.SaleRepository;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.*;

@Service
public class HksNotificationService {
    private final HksNotificationRepository notifications;
    private final HksSubmissionAttemptRepository attempts;
    private final HksNotificationStatusHistoryRepository history;
    private final HksReconciliationAttemptRepository reconciliations;
    private final HksAccountRepository accounts;
    private final HksProductMappingRepository productMappings;
    private final HksWorkplaceMappingRepository workplaceMappings;
    private final HksReferenceEntryRepository references;
    private final GoodsReceiptRepository goodsReceipts;
    private final ConsignmentReceiptRepository consignments;
    private final InboundShipmentDraftRepository inboundDrafts;
    private final HksKunyeAllocationRepository kunyeAllocations;
    private final HksKunyeAllocationLotBindingRepository kunyeAllocationBindings;
    private final HksRusumCalculationService rusumCalculation;
    private final HksSubmissionPayloadVault payloadVault;
    private final CurrentUser current;
    private final AuditService audit;
    private final EntityManager entityManager;
    private final SaleRepository sales;

    public HksNotificationService(HksNotificationRepository notifications,
            HksSubmissionAttemptRepository attempts, HksNotificationStatusHistoryRepository history,
            HksReconciliationAttemptRepository reconciliations,
            HksAccountRepository accounts, HksProductMappingRepository productMappings,
            HksWorkplaceMappingRepository workplaceMappings, HksReferenceEntryRepository references,
            GoodsReceiptRepository goodsReceipts, ConsignmentReceiptRepository consignments,
            InboundShipmentDraftRepository inboundDrafts, HksKunyeAllocationRepository kunyeAllocations,
            HksKunyeAllocationLotBindingRepository kunyeAllocationBindings, HksRusumCalculationService rusumCalculation,
            HksSubmissionPayloadVault payloadVault, CurrentUser current, AuditService audit, EntityManager entityManager,
            SaleRepository sales) {
        this.notifications = notifications; this.attempts = attempts; this.history = history;
        this.reconciliations = reconciliations;
        this.accounts = accounts; this.productMappings = productMappings; this.workplaceMappings = workplaceMappings;
        this.references = references; this.goodsReceipts = goodsReceipts; this.consignments = consignments;
        this.inboundDrafts = inboundDrafts; this.kunyeAllocations = kunyeAllocations;
        this.kunyeAllocationBindings = kunyeAllocationBindings; this.rusumCalculation = rusumCalculation;
        this.payloadVault = payloadVault; this.current = current;
        this.audit = audit; this.entityManager = entityManager;
        this.sales = sales;
    }

    @Transactional
    public HksNotificationResponse create(CreateHksNotificationRequest request) {
        UUID organizationId = current.organizationId();
        HksAccount account = accounts.findByIdForUpdate(request.accountId(), organizationId)
                .orElseThrow(HksResourceNotFoundException::new);
        Source source = source(request.sourceType(), request.sourceId(), organizationId, account.getId(), request.payload());
        HksProductMapping productMapping = productMappings.findForUpdate(request.productMappingId(), organizationId)
                .orElseThrow(HksResourceNotFoundException::new);
        validateProductMapping(account, productMapping, request.payload(), source);
        HksWorkplaceMapping workplace = workplace(request.workplaceMappingId(), account, source.branch(), request.payload(), organizationId);
        validateNotificationType(account, request.payload().notificationTypeId(), organizationId);
        HksNotification predecessor = request.predecessorNotificationId() == null ? null
                : notifications.findByIdAndOrganizationId(request.predecessorNotificationId(), organizationId)
                    .orElseThrow(HksResourceNotFoundException::new);
        String commandKey = hash(String.join("|", organizationId.toString(), account.getId().toString(),
                request.sourceType().name(), request.sourceId().toString(), "BILDIRIM_KAYDET",
                Integer.toString(request.commandVersion())));
        String mappingHash = mappingHash(productMapping, workplace);
        HksSubmissionPayloadVault.SealedPayload sealed = payloadVault.seal(request.payload());
        Optional<HksNotification> replay = notifications.findByOrganizationIdAndBusinessCommandKey(organizationId, commandKey);
        if (replay.isPresent()) {
            if (!replay.get().getPayloadHash().equals(sealed.payloadHash())
                    || !replay.get().getMappingSnapshotHash().equals(mappingHash)) {
                throw new HksConfigurationConflictException("The HKS command key is already used with a different immutable payload");
            }
            return HksNotificationResponse.from(replay.get());
        }
        AppUser actor = entityManager.getReference(AppUser.class, current.userId());
        HksNotification notification = new HksNotification(current.organization(), account, source.branch(),
                request.sourceType(), request.sourceId(), request.commandVersion(), commandKey, sealed.payloadHash(),
                mappingHash, sealed.schemaVersion(), sealed.encrypted(), productMapping, workplace, predecessor, actor);
        notification = notifications.saveAndFlush(notification);
        history.save(new HksNotificationStatusHistory(notification.getOrganization(), notification, null,
                HksNotificationStatus.DRAFT, "CREATED", null, null, actor, null, Instant.now()));
        audit.record(organizationId, source.branch().getId(), AuditEntityType.HKS_NOTIFICATION, notification.getId(),
                AuditAction.CREATE, Map.of("commandStatus", notification.getStatus(), "commandKeyHash", commandKey,
                        "sourceType", request.sourceType(), "sourceId", request.sourceId()));
        if (source.allocation() != null) {
            // Phase 5E: rüsum liability attaches to bildirim completion (Yönetmelik m.44/7), so the
            // local calculation is snapshotted here, in the same transaction as this notification's
            // own creation - never earlier (mere reservation/confirmation of the allocation is not a
            // bildirim) and never later (a retry of this same notification must not recompute it).
            HksRusumAssessment assessment = rusumCalculation.assessNewAllocationNotification(
                    source.allocation(), request.payload(), workplace, productMapping, notification);
            auditRusum(notification, assessment);
        }
        return HksNotificationResponse.from(notification);
    }

    @Transactional
    public HksNotificationResponse approve(UUID id) {
        HksNotification value = getForUpdate(id);
        if (!value.getAccount().isEnabled() || value.getAccount().getAccountMode() != HksAccountMode.READ_WRITE) {
            throw new HksInvalidRequestException("An enabled READ_WRITE HKS account is required before approval");
        }
        requireMappingsUnchanged(value);
        HksNotificationStatus previous = value.getStatus();
        AppUser actor = entityManager.getReference(AppUser.class, current.userId());
        value.approve(actor, Instant.now());
        recordHistory(value, previous, value.getStatus(), "APPROVED", null, actor, null);
        audit(value, AuditAction.CONFIRM, previous);
        return HksNotificationResponse.from(value);
    }

    @Transactional
    public HksNotificationResponse cancel(UUID id, HksNotificationActionRequest request) {
        HksNotification value = getForUpdate(id);
        HksNotificationStatus previous = value.getStatus();
        AppUser actor = entityManager.getReference(AppUser.class, current.userId());
        value.cancelBeforeSend(actor, Instant.now());
        String reasonHash = hash(request.reason());
        recordHistory(value, previous, value.getStatus(), "CANCELLED_BEFORE_SEND", reasonHash, actor, null);
        audit(value, AuditAction.CANCEL, previous);
        return HksNotificationResponse.from(value);
    }

    @Transactional
    public HksNotificationResponse approveSafeRetry(UUID id, HksNotificationActionRequest request) {
        HksNotification value = getForUpdate(id);
        HksSubmissionAttempt last = attempts.findFirstByNotificationIdAndOrganizationIdOrderByAttemptNumberDesc(
                id, current.organizationId()).orElseThrow(() -> new HksInvalidRequestException("No HKS attempt exists"));
        if (!safeManualRetry(last) || value.getStatus() == HksNotificationStatus.UNKNOWN_OUTCOME) {
            throw new HksInvalidRequestException("The prior HKS outcome is not proven safe to retry");
        }
        if (!value.getAccount().isEnabled() || value.getAccount().getAccountMode() != HksAccountMode.READ_WRITE) {
            throw new HksInvalidRequestException("An enabled READ_WRITE HKS account is required before retry approval");
        }
        requireMappingsUnchanged(value);
        HksNotificationStatus previous = value.getStatus();
        AppUser actor = entityManager.getReference(AppUser.class, current.userId());
        String reasonHash = hash(request.reason());
        value.approveProvenSafeRetry(actor, Instant.now(), reasonHash);
        recordHistory(value, previous, value.getStatus(), "MANUAL_SAFE_RETRY", reasonHash, actor, null);
        audit(value, AuditAction.CONFIRM, previous);
        return HksNotificationResponse.from(value);
    }

    @Transactional(readOnly = true)
    public List<HksNotificationResponse> list(HksNotificationStatus status) {
        UUID organizationId = current.organizationId();
        List<HksNotification> values = status == null
                ? notifications.findAllByOrganizationIdOrderByCreatedAtDesc(organizationId)
                : notifications.findAllByOrganizationIdAndStatusOrderByCreatedAtDesc(organizationId, status);
        return values.stream().map(HksNotificationResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public HksNotificationResponse get(UUID id) {
        return HksNotificationResponse.from(notifications.findByIdAndOrganizationId(id, current.organizationId())
                .orElseThrow(HksResourceNotFoundException::new));
    }

    @Transactional(readOnly = true)
    public List<HksSubmissionAttemptResponse> attempts(UUID id) {
        get(id);
        return attempts.findAllByNotificationIdAndOrganizationIdOrderByAttemptNumberAsc(id, current.organizationId())
                .stream().map(HksSubmissionAttemptResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<HksNotificationHistoryResponse> history(UUID id) {
        get(id);
        return history.findAllByNotificationIdAndOrganizationIdOrderByOccurredAtAsc(id, current.organizationId())
                .stream().map(HksNotificationHistoryResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<HksReconciliationAttemptResponse> reconciliations(UUID id) {
        get(id);
        return reconciliations.findAllByNotificationIdAndOrganizationIdOrderByAttemptedAtAsc(id, current.organizationId())
                .stream().map(HksReconciliationAttemptResponse::from).toList();
    }

    private HksNotification getForUpdate(UUID id) {
        return notifications.findForUpdate(id, current.organizationId()).orElseThrow(HksResourceNotFoundException::new);
    }

    private Source source(HksNotificationSourceType type, UUID id, UUID organizationId, UUID accountId,
            HksNotificationPayload payload) {
        return switch (type) {
            case GOODS_RECEIPT -> {
                GoodsReceipt value = goodsReceipts.findById(id).filter(item -> organizationId.equals(item.getOrganization().getId()))
                        .orElseThrow(HksResourceNotFoundException::new);
                yield new Source(value.getBranch(), null);
            }
            case CONSIGNMENT_RECEIPT -> {
                ConsignmentReceipt value = consignments.findByIdAndOrganizationId(id, organizationId)
                        .orElseThrow(HksResourceNotFoundException::new);
                yield new Source(value.getBranch(), null);
            }
            case INBOUND_SHIPMENT -> {
                InboundShipmentDraft value = inboundDrafts.findByIdAndOrganizationId(id, organizationId)
                        .orElseThrow(HksResourceNotFoundException::new);
                yield new Source(value.getBranch(), null);
            }
            case SALE_KUNYE_ALLOCATION -> {
                // Phase 5D: never accept local reservation or confirmation as proof that HKS has
                // actually been told - this only gates which already-CONFIRMED, physically-bound
                // allocations are even ELIGIBLE to enter the same durable DRAFT->READY->SENDING->
                // CONFIRMED outbox lifecycle every other source type already goes through. Actual
                // delivery certainty still comes only from a real HksSubmissionAttempt outcome.
                HksKunyeAllocation allocation = kunyeAllocations.findForUpdate(id, organizationId)
                        .orElseThrow(HksResourceNotFoundException::new);
                if (!allocation.getAccount().getId().equals(accountId)) throw new HksResourceNotFoundException();
                if (allocation.getStatus() != HksKunyeAllocationStatus.CONFIRMED) {
                    throw new HksInvalidRequestException(
                            "Only a CONFIRMED regulatory allocation can be notified to HKS");
                }
                Sale sale = sales.findByIdForUpdate(allocation.getSaleItem().getSale().getId())
                        .filter(value -> organizationId.equals(value.getOrganization().getId()))
                        .orElseThrow(HksResourceNotFoundException::new);
                if (sale.getStatus() != SaleStatus.COMPLETED) {
                    throw new HksInvalidRequestException(
                            "The underlying sale must currently be COMPLETED before HKS notification creation");
                }
                // Full recorded quantity, not merely "a row exists": see
                // HksKunyeAllocationLotBindingRepository#sumBoundQuantityForAllocation.
                List<HksKunyeAllocationLotBinding> physicalBindings = kunyeAllocationBindings
                        .findAllByOrganizationIdAndKunyeAllocationIdOrderByCreatedAtAsc(
                                organizationId, allocation.getId());
                BigDecimal boundQuantity = physicalBindings.stream()
                        .map(HksKunyeAllocationLotBinding::getBoundQuantity)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                if (boundQuantity.compareTo(allocation.getAllocatedQuantity()) < 0) {
                    throw new HksInvalidRequestException(
                            "A CONFIRMED allocation requires fully-recorded immutable physical lot binding evidence before it can be notified");
                }
                boolean mismatchedPhysicalProduct = physicalBindings.stream().anyMatch(binding ->
                        !allocation.getSaleItem().getId().equals(
                                binding.getSaleItemLotAllocation().getSaleItem().getId())
                        || !allocation.getSaleItem().getProduct().getId().equals(
                                binding.getSaleItemLotAllocation().getLot().getProduct().getId())
                        || binding.getSaleItemLotAllocation().getLot().getUnit() != allocation.getAllocatedUnit());
                if (mismatchedPhysicalProduct) {
                    throw new HksInvalidRequestException(
                            "The HKS notification product must be backed by the actual consumed destination-lot allocation");
                }
                if (payload.goods().quantity().compareTo(allocation.getAllocatedQuantity()) != 0) {
                    throw new HksInvalidRequestException(
                            "Notified quantity must exactly match the confirmed regulatory allocation quantity");
                }
                yield new Source(sale.getBranch(), allocation);
            }
        };
    }

    private static void validateProductMapping(HksAccount account, HksProductMapping mapping,
            HksNotificationPayload payload, Source source) {
        if (!account.getId().equals(mapping.getAccount().getId()) || mapping.getStatus() != HksProductMappingStatus.APPROVED
                || !mapping.getHksProductId().equals(payload.goods().productId())
                || !optionalEquals(mapping.getHksVarietyId(), payload.goods().productVarietyId())
                || !optionalEquals(mapping.getHksQuantityUnitId(), payload.goods().quantityUnitId())) {
            throw new HksInvalidRequestException("An approved exact HKS product mapping is required");
        }
        if (source.allocation() == null) return;
        var saleItem = source.allocation().getSaleItem();
        var physicalProduct = saleItem.getProduct();
        var physicalVariant = physicalProduct.getOfficialVariant();
        if (physicalVariant == null
                || !mapping.getOfficialProduct().getId().equals(physicalVariant.getProduct().getId())
                || mapping.getOfficialVariant() == null
                || !mapping.getOfficialVariant().getId().equals(physicalVariant.getId())
                || source.allocation().getAllocatedUnit() != saleItem.getUnit()
                || physicalVariant.initialCommercialUnit() != source.allocation().getAllocatedUnit()) {
            throw new HksInvalidRequestException(
                    "The approved HKS product mapping must match the actual sale allocation product, variant and physical unit");
        }
    }

    private HksWorkplaceMapping workplace(UUID id, HksAccount account, Branch branch,
            HksNotificationPayload payload, UUID organizationId) {
        String external = payload.destination() == null ? null : payload.destination().workplaceId();
        if (id == null) {
            if (external != null) throw new HksInvalidRequestException("An approved workplace mapping is required");
            return null;
        }
        HksWorkplaceMapping value = workplaceMappings.findByIdAndOrganizationId(id, organizationId)
                .orElseThrow(HksResourceNotFoundException::new);
        if (!account.getId().equals(value.getAccount().getId()) || !branch.getId().equals(value.getBranch().getId())
                || !value.isActive() || value.getVerificationStatus() != HksWorkplaceVerificationStatus.APPROVED
                || !Objects.equals(external, value.getExternalId())) {
            throw new HksInvalidRequestException("An active approved exact HKS workplace mapping is required");
        }
        return value;
    }

    private void validateNotificationType(HksAccount account, String externalId, UUID organizationId) {
        if (!references.existsByOrganizationIdAndAccountIdAndDatasetAndExternalIdAndParentExternalIdAndCurrentlyObservedTrue(
                organizationId, account.getId(), "BILDIRIM_TURLERI", externalId, "")) {
            throw new HksInvalidRequestException("Notification type must be an observed HKS reference identity");
        }
    }

    private static boolean optionalEquals(String mappingValue, String payloadValue) {
        return Objects.equals(mappingValue == null || mappingValue.isBlank() ? null : mappingValue,
                payloadValue == null || payloadValue.isBlank() ? null : payloadValue);
    }

    private static boolean safeManualRetry(HksSubmissionAttempt attempt) {
        // A response, including business/auth/HTTP rejection, is not a general idempotency proof.
        // The same immutable command may be retried only when transmission was conclusively absent.
        return attempt.getDeliveryCertainty() == HksDeliveryCertainty.NOT_SENT;
    }

    private static void requireMappingsUnchanged(HksNotification value) {
        if ((value.getProductMapping() != null && value.getProductMappingVersion() != value.getProductMapping().getVersion())
                || (value.getWorkplaceMapping() != null && value.getWorkplaceMappingVersion() != value.getWorkplaceMapping().getVersion())) {
            throw new HksInvalidRequestException("HKS mapping changed after the immutable command snapshot was created");
        }
    }

    private void recordHistory(HksNotification value, HksNotificationStatus from, HksNotificationStatus to,
            String category, String reasonHash, AppUser actor, String worker) {
        history.save(new HksNotificationStatusHistory(value.getOrganization(), value, from, to, category,
                reasonHash, value.getAttemptCount() == 0 ? null : value.getAttemptCount(), actor, worker, Instant.now()));
    }

    private void audit(HksNotification value, AuditAction action, HksNotificationStatus previous) {
        audit.record(value.getOrganization().getId(), value.getBranch().getId(), AuditEntityType.HKS_NOTIFICATION,
                value.getId(), action, Map.of("fromStatus", previous, "toStatus", value.getStatus(),
                        "attemptNumber", value.getAttemptCount()));
    }

    private void auditRusum(HksNotification notification, HksRusumAssessment assessment) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("rusumOutcome", assessment.getOutcome());
        if (assessment.getOutcome() == HksRusumOutcome.CALCULATED) metadata.put("amount", assessment.getCalculatedAmount());
        if (assessment.getOutcome() == HksRusumOutcome.NOT_APPLICABLE) metadata.put("exemptionReason", assessment.getExemptionReason());
        if (assessment.getOutcome() == HksRusumOutcome.NEEDS_REVIEW) metadata.put("reasonHash", hash(assessment.getReviewReason()));
        audit.record(notification.getOrganization().getId(), notification.getBranch().getId(),
                AuditEntityType.HKS_RUSUM_ASSESSMENT, assessment.getId(), AuditAction.CREATE, metadata);
    }

    private static String mappingHash(HksProductMapping product, HksWorkplaceMapping workplace) {
        return hash(product.getId() + ":" + product.getVersion() + ":"
                + (workplace == null ? "NONE" : workplace.getId() + ":" + workplace.getVersion()));
    }
    public static String hash(String value) { return hash(value.getBytes(StandardCharsets.UTF_8)); }
    public static String hash(byte[] value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value)); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
    private record Source(Branch branch, HksKunyeAllocation allocation) {}
}
