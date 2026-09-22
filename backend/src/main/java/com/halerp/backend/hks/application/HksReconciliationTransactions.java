package com.halerp.backend.hks.application;

import com.halerp.backend.hks.api.dto.HksNotificationResponse;
import com.halerp.backend.hks.domain.*;
import com.halerp.backend.hks.integration.contract.HksOperation;
import com.halerp.backend.hks.persistence.*;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Local reconciliation snapshots/finalization; remote read is never performed here. */
@Service
public class HksReconciliationTransactions {
    private final HksNotificationRepository notifications;
    private final HksReconciliationAttemptRepository attempts;
    private final HksNotificationStatusHistoryRepository history;
    private final EntityManager entityManager;

    public HksReconciliationTransactions(HksNotificationRepository notifications,
            HksReconciliationAttemptRepository attempts, HksNotificationStatusHistoryRepository history,
            EntityManager entityManager) {
        this.notifications = notifications; this.attempts = attempts; this.history = history;
        this.entityManager = entityManager;
    }

    @Transactional(readOnly = true)
    public Snapshot snapshot(UUID organizationId, UUID notificationId) {
        HksNotification value = notifications.findByIdAndOrganizationId(notificationId, organizationId)
                .orElseThrow(HksResourceNotFoundException::new);
        if (value.getStatus() != HksNotificationStatus.UNKNOWN_OUTCOME) {
            throw new HksInvalidRequestException("Only an UNKNOWN_OUTCOME HKS command can be reconciled");
        }
        return new Snapshot(organizationId, value.getAccount().getId(), value.getId(), value.encryptedPayload(),
                value.getPayloadHash(), value.getPayloadSchemaVersion());
    }

    @Transactional
    public HksNotificationResponse finish(Snapshot snapshot, UUID actorId, Decision decision) {
        HksNotification value = notifications.findForUpdate(snapshot.notificationId(), snapshot.organizationId())
                .orElseThrow(HksResourceNotFoundException::new);
        if (value.getStatus() != HksNotificationStatus.UNKNOWN_OUTCOME) {
            return HksNotificationResponse.from(value);
        }
        AppUser actor = actorId == null ? null : entityManager.getReference(AppUser.class, actorId);
        attempts.save(new HksReconciliationAttempt(value.getOrganization(), value,
                HksOperation.BILDIRIMCININ_YAPTIGI.operationName(), decision.criteriaHash(),
                decision.resultCount(), decision.decision(), decision.matchedIdentifierHash(),
                decision.safeFailureCategory(), actor, Instant.now()));
        HksNotificationStatus previous = value.getStatus();
        if (decision.decision() == HksReconciliationDecision.CONFIRMED) {
            value.confirmed(Instant.now(), decision.uniqueId(), decision.kunyeNo(),
                    decision.rusum(), decision.evidenceHash());
        } else if (decision.decision() != HksReconciliationDecision.QUERY_FAILED_REMAINS_UNKNOWN) {
            value.requiresReview("RECONCILIATION_INCONCLUSIVE", decision.decision().name(), null);
        }
        if (value.getStatus() != previous) {
            history.save(new HksNotificationStatusHistory(value.getOrganization(), value, previous, value.getStatus(),
                    decision.decision().name(), null, value.getAttemptCount(), actor, null, Instant.now()));
        }
        return HksNotificationResponse.from(value);
    }

    public record Snapshot(UUID organizationId, UUID accountId, UUID notificationId,
                           EncryptedHksSubmissionPayload encrypted, String payloadHash, short payloadSchemaVersion) {}
    public record Decision(HksReconciliationDecision decision, String criteriaHash, Integer resultCount,
                           String matchedIdentifierHash, String safeFailureCategory, String uniqueId,
                           String kunyeNo, BigDecimal rusum, String evidenceHash) {}
}
