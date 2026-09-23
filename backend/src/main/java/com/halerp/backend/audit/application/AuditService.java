package com.halerp.backend.audit.application;

import com.halerp.backend.audit.domain.*;
import com.halerp.backend.audit.persistence.AuditEventRepository;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.platform.domain.PlatformUser;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

@Service
public class AuditService {
    private static final Set<String> ALLOWED_METADATA_KEYS = Set.of(
            "fromStatus", "toStatus", "fromActive", "toActive", "itemCount", "entityLabel",
            "receiptNumber", "saleNumber", "businessNumber", "referenceNumber", "username", "code", "amount",
            "type", "quantity", "unit", "transferNumber", "sourceBranchCode", "destinationBranchCode",
            "oldRoles", "newRoles", "addedBranchIds", "removedBranchIds", "changedFields", "sourceCode",
            "manualRuleCount", "treasuryAccountCode", "sourceAccountCode", "destinationAccountCode",
            "fromRiskStatus", "toRiskStatus", "validFrom", "validTo", "reasonChanged",
            "entityType", "entityId", "dueAtChanged", "assigneeChanged", "priorityChanged",
            "batchId", "importType", "totalRowCount", "validRowCount", "invalidRowCount",
            "importedRowCount", "skippedRowCount", "adoptionDate", "knownCost", "result",
            "planCode", "fromExpiresAt", "toExpiresAt", "fromDestination", "toDestination",
            "fromOperatingModePolicy", "toOperatingModePolicy", "fromDefaultBusinessMode",
            "toDefaultBusinessMode", "accountMode", "fromAccountMode", "toAccountMode",
            "credentialVersion", "environmentProfile", "externalWorkplaceType", "mappingStatus",
            "operation", "dataset", "resultCount", "syncStatus", "failureCategory",
            "remoteVerificationStatus", "hksProductId", "mappingId", "healthStatus", "latencyMs",
            "observationCount", "newObservationCount", "replayCount", "changedObservationCount",
            "draftStatus", "sourceCount", "lineCount", "groupingAmbiguous", "resolutionStatus",
            "acceptedQuantity", "rejectedQuantity", "discrepancyQuantity", "discrepancyReason",
            "receiptType", "convertedReceiptId", "remoteChanged", "commandStatus", "attemptNumber",
            "deliveryCertainty", "retryDecision", "responseHash", "commandKeyHash", "sourceType",
            "sourceId", "reasonHash", "writeDispatchEnabled",
            "externalKunyeNo", "kunyeStatus", "uniqueIdConflict",
            "lotId", "kunyeId", "associationStatus", "correctsAssociationId", "releaseReason",
            "saleItemId", "allocationStatus", "rusumOutcome", "exemptionReason", "classification",
            "settlementNumber", "netPayableAmount", "commissionAmount", "grossProceedsAmount");
    private final AuditEventRepository repository;
    private final CurrentUser currentUser;
    private final EntityManager entityManager;

    public AuditService(AuditEventRepository repository, CurrentUser currentUser, EntityManager entityManager) {
        this.repository = repository; this.currentUser = currentUser; this.entityManager = entityManager;
    }

    /** Call explicitly inside the same @Transactional business method as the audited mutation. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(UUID organizationId, UUID branchId, AuditEntityType entityType,
                       UUID entityId, AuditAction action, Map<String, ?> metadata) {
        if (!currentUser.organizationId().equals(organizationId)) {
            throw new IllegalArgumentException("Audit organization does not match authenticated organization");
        }
        Map<String, Object> safeMetadata = safeMetadata(metadata);
        Organization organization = entityManager.getReference(Organization.class, organizationId);
        Branch branch = branchId == null ? null : entityManager.getReference(Branch.class, branchId);
        AppUser actor = entityManager.getReference(AppUser.class, currentUser.userId());
        repository.save(new AuditEvent(organization, branch, actor, entityType, entityId,
                action, Instant.now(), safeMetadata));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordPlatform(UUID organizationId, AuditEntityType entityType, UUID entityId,
                               AuditAction action, Map<String, ?> metadata) {
        if (!currentUser.isPlatformAdmin()) throw new IllegalArgumentException("Platform administrator required");
        Map<String, Object> safeMetadata = safeMetadata(metadata);
        Organization organization = organizationId == null ? null : entityManager.getReference(Organization.class, organizationId);
        PlatformUser actor = entityManager.getReference(PlatformUser.class, currentUser.userId());
        repository.save(new AuditEvent(organization, null, actor, entityType, entityId,
                action, Instant.now(), safeMetadata));
    }

    static Map<String, Object> safeMetadata(Map<String, ?> metadata) {
        if (metadata == null || metadata.isEmpty()) return Map.of();
        Map<String, Object> result = new LinkedHashMap<>();
        for (var entry : metadata.entrySet()) {
            if (!ALLOWED_METADATA_KEYS.contains(entry.getKey())) {
                throw new IllegalArgumentException("Unsupported audit metadata key: " + entry.getKey());
            }
            result.put(entry.getKey(), safeValue(entry.getValue()));
        }
        return Map.copyOf(result);
    }

    private static Object safeValue(Object value) {
        if (value == null || value instanceof String || value instanceof Boolean
                || value instanceof Integer || value instanceof Long || value instanceof BigDecimal
                || value instanceof UUID) return value;
        if (value instanceof Enum<?> enumValue) return enumValue.name();
        if (value instanceof Collection<?> collection) return collection.stream()
                .map(AuditService::safeScalar).toList();
        throw new IllegalArgumentException("Unsupported audit metadata value type");
    }
    private static Object safeScalar(Object value) {
        if (value instanceof String || value instanceof UUID) return value;
        if (value instanceof Enum<?> enumValue) return enumValue.name();
        throw new IllegalArgumentException("Unsupported audit metadata collection value type");
    }
}
