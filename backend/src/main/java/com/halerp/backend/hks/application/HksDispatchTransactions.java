package com.halerp.backend.hks.application;

import com.halerp.backend.hks.application.port.HksCommandGateway;
import com.halerp.backend.hks.domain.*;
import com.halerp.backend.hks.integration.soap.HksWriteException;
import com.halerp.backend.hks.integration.soap.HksWriteProperties;
import com.halerp.backend.hks.persistence.*;
import com.halerp.backend.sale.domain.Sale;
import com.halerp.backend.sale.domain.SaleStatus;
import com.halerp.backend.sale.persistence.SaleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

/** Every public method is one short database transaction; this class never invokes SOAP. */
@Service
public class HksDispatchTransactions {
    private final HksNotificationRepository notifications;
    private final HksSubmissionAttemptRepository attempts;
    private final HksNotificationStatusHistoryRepository history;
    private final HksKunyeAllocationRepository kunyeAllocations;
    private final HksKunyeAllocationLotBindingRepository kunyeAllocationBindings;
    private final HksRusumCalculationService rusumCalculation;
    private final HksWriteProperties properties;
    private final SaleRepository sales;

    public HksDispatchTransactions(HksNotificationRepository notifications,
            HksSubmissionAttemptRepository attempts, HksNotificationStatusHistoryRepository history,
            HksKunyeAllocationRepository kunyeAllocations, HksKunyeAllocationLotBindingRepository kunyeAllocationBindings,
            HksRusumCalculationService rusumCalculation, HksWriteProperties properties, SaleRepository sales) {
        this.notifications = notifications; this.attempts = attempts; this.history = history;
        this.kunyeAllocations = kunyeAllocations; this.kunyeAllocationBindings = kunyeAllocationBindings;
        this.rusumCalculation = rusumCalculation;
        this.properties = properties;
        this.sales = sales;
    }

    @Transactional
    public List<Claim> claimEligible() {
        if (!properties.isDispatchEnabled()) return List.of();
        Instant now = Instant.now();
        List<Claim> claims = new ArrayList<>();
        for (HksNotification notification : notifications.claimCandidatesForEnabledSources(
                now, properties.getClaimBatchSize(), properties.isSaleDispatchEnabled())) {
            // Fail-closed, source-specific kill switch (Phase 5D): the official outbound HKS sales
            // contract is unverified, so a SALE_KUNYE_ALLOCATION notification must never even be
            // claimed - let alone dispatched - while halerp.hks.write.sale-dispatch-enabled is
            // false, regardless of the general dispatchEnabled switch already checked above. It is
            // simply skipped and left in READY/RETRY_WAIT for a later poll once explicitly enabled;
            // no attempt row or status transition is recorded for a notification that was never
            // even considered.
            if (notification.getSourceType() == HksNotificationSourceType.SALE_KUNYE_ALLOCATION
                    && !properties.isSaleDispatchEnabled()) {
                continue;
            }
            HksNotificationStatus previous = notification.getStatus();
            UUID token = UUID.randomUUID();
            notification.claim(properties.getWorkerId(), token, now, properties.getLeaseDuration());
            attempts.save(new HksSubmissionAttempt(notification.getOrganization(), notification,
                    notification.getAttemptCount(), token, properties.getWorkerId(), now, notification.getLeaseUntil()));
            record(notification, previous, HksNotificationStatus.SENDING, "WORKER_CLAIM", properties.getWorkerId());
            claims.add(new Claim(notification.getOrganization().getId(), notification.getAccount().getId(),
                    notification.getId(), notification.getAttemptCount(), token, properties.getWorkerId()));
        }
        return List.copyOf(claims);
    }

    @Transactional
    public DispatchSnapshot prepare(Claim claim) {
        HksNotification notification = locked(claim);
        HksSubmissionAttempt attempt = attempt(claim);
        if (!claimed(notification, claim) || !leaseActive(notification)) return null;
        if (!notification.getAccount().isEnabled() || notification.getAccount().getAccountMode() != HksAccountMode.READ_WRITE
                || mappingChanged(notification) || saleSourceNoLongerEligible(notification)) {
            attempt.complete(Instant.now(), HksDeliveryCertainty.NOT_SENT, HksSubmissionOutcome.MAPPING_CHANGED,
                    null, null, null, null, null, null, "REVIEW", "MAPPING_OR_ACCOUNT_CHANGED", null);
            HksNotificationStatus previous = notification.getStatus();
            notification.requiresReview("MAPPING_OR_ACCOUNT_CHANGED", null, null);
            record(notification, previous, notification.getStatus(), "MAPPING_OR_ACCOUNT_CHANGED", claim.workerId());
            return null;
        }
        return new DispatchSnapshot(claim, notification.encryptedPayload(), notification.getPayloadHash(),
                notification.getPayloadSchemaVersion());
    }

    @Transactional
    public boolean markDispatchStarted(Claim claim) {
        HksNotification notification = locked(claim);
        HksSubmissionAttempt attempt = attempt(claim);
        if (!claimed(notification, claim) || !leaseActive(notification) || attempt.getCompletedAt() != null) return false;
        if (!properties.isDispatchEnabled()) {
            attempt.complete(Instant.now(), HksDeliveryCertainty.NOT_SENT, HksSubmissionOutcome.CONNECTION_FAILURE,
                    null, null, null, null, null, null, "DEFERRED_BY_KILL_SWITCH", "KILL_SWITCH_OFF", null);
            HksNotificationStatus previous = notification.getStatus();
            notification.retryWait("KILL_SWITCH_OFF", null, Instant.now());
            record(notification, previous, notification.getStatus(), "KILL_SWITCH_OFF", claim.workerId());
            return false;
        }
        // Defense-in-depth re-check mirroring the kill switch immediately above: closes the window
        // where a SALE_KUNYE_ALLOCATION notification was claimed while the sale-dispatch switch was
        // on and the switch was then flipped back off before this later step runs.
        if (notification.getSourceType() == HksNotificationSourceType.SALE_KUNYE_ALLOCATION
                && !properties.isSaleDispatchEnabled()) {
            attempt.complete(Instant.now(), HksDeliveryCertainty.NOT_SENT, HksSubmissionOutcome.CONNECTION_FAILURE,
                    null, null, null, null, null, null, "DEFERRED_BY_KILL_SWITCH", "SALE_DISPATCH_DISABLED", null);
            HksNotificationStatus previous = notification.getStatus();
            notification.retryWait("SALE_DISPATCH_DISABLED", null, Instant.now());
            record(notification, previous, notification.getStatus(), "SALE_DISPATCH_DISABLED", claim.workerId());
            return false;
        }
        if (mappingChanged(notification)) {
            attempt.complete(Instant.now(), HksDeliveryCertainty.NOT_SENT, HksSubmissionOutcome.MAPPING_CHANGED,
                    null, null, null, null, null, null, "REVIEW", "MAPPING_CHANGED", null);
            HksNotificationStatus previous = notification.getStatus();
            notification.requiresReview("MAPPING_CHANGED", null, null);
            record(notification, previous, notification.getStatus(), "MAPPING_CHANGED", claim.workerId());
            return false;
        }
        // Last transactional boundary before the un-transacted network call (HksSubmissionWorker
        // calls commands.submit(...) only after this method returns true, with no open DB
        // transaction). prepare() already re-checked source eligibility once, but a concurrent
        // HksKunyeAllocationService.reverse() could still land in the window between prepare()
        // committing and this method running - the two are separate transactions with nothing
        // holding the allocation lock across them. saleSourceNoLongerEligible() acquires the same
        // PESSIMISTIC_WRITE lock on the HksKunyeAllocation row that reverse() itself takes, so
        // whichever of the two gets there first is fully serialized ahead of the other: if
        // reverse() already committed, this read observes REVERSED and blocks dispatch here; if
        // reverse() is still in flight, this call blocks until it finishes and then sees the
        // final, true state - never a stale mid-flight snapshot.
        if (saleSourceNoLongerEligible(notification)) {
            attempt.complete(Instant.now(), HksDeliveryCertainty.NOT_SENT, HksSubmissionOutcome.MAPPING_CHANGED,
                    null, null, null, null, null, null, "REVIEW", "SALE_SOURCE_NO_LONGER_ELIGIBLE", null);
            HksNotificationStatus previous = notification.getStatus();
            notification.requiresReview("SALE_SOURCE_NO_LONGER_ELIGIBLE", null, null);
            record(notification, previous, notification.getStatus(), "SALE_SOURCE_NO_LONGER_ELIGIBLE", claim.workerId());
            return false;
        }
        attempt.markDispatchStarted(Instant.now());
        return true;
    }

    @Transactional
    public void failBeforeDispatch(Claim claim, String category) {
        HksNotification notification = locked(claim);
        HksSubmissionAttempt attempt = attempt(claim);
        if (!claimed(notification, claim) || attempt.getCompletedAt() != null || attempt.getDispatchStartedAt() != null) return;
        attempt.complete(Instant.now(), HksDeliveryCertainty.NOT_SENT, HksSubmissionOutcome.DATA_QUALITY_ERROR,
                null, null, null, null, null, null, "REVIEW", category, null);
        HksNotificationStatus previous = notification.getStatus();
        notification.requiresReview(category, null, null);
        record(notification, previous, notification.getStatus(), category, claim.workerId());
    }

    @Transactional
    public boolean finishResult(Claim claim, HksCommandGateway.CommandResult result) {
        HksNotification notification = locked(claim);
        HksSubmissionAttempt attempt = attempt(claim);
        if (!claimed(notification, claim) || attempt.getCompletedAt() != null || attempt.getDispatchStartedAt() == null) return false;
        HksSubmissionOutcome outcome = result.businessSuccess() ? HksSubmissionOutcome.CONFIRMED
                : HksSubmissionOutcome.BUSINESS_REJECTION;
        attempt.complete(Instant.now(), HksDeliveryCertainty.RESPONSE_RECEIVED, outcome,
                result.httpStatus(), String.join(",", result.remoteCodes()), result.responseHash(),
                result.externalUniqueId(), result.externalKunyeNumber(), result.remoteRusumAmount(),
                "NO_AUTO_RETRY", outcome.name(), result.remoteMessageCode());
        HksNotificationStatus previous = notification.getStatus();
        if (result.businessSuccess()) {
            Instant now = Instant.now();
            notification.confirmed(now, result.externalUniqueId(), result.externalKunyeNumber(),
                    result.remoteRusumAmount(), result.responseHash());
            if (notification.getSourceType() == HksNotificationSourceType.SALE_KUNYE_ALLOCATION) {
                // Opaque remote response evidence only - recorded alongside the local calculation
                // for auditability, never a correction of it and never a financial posting.
                rusumCalculation.recordOfficialAmount(notification.getOrganization().getId(), notification.getSourceId(),
                        notification, result.remoteRusumAmount(), now);
            }
        } else {
            notification.failedFinal(outcome.name(), result.remoteMessageCode());
        }
        record(notification, previous, notification.getStatus(), outcome.name(), claim.workerId());
        return true;
    }

    @Transactional
    public boolean finishFailure(Claim claim, HksWriteException failure) {
        HksNotification notification = locked(claim);
        HksSubmissionAttempt attempt = attempt(claim);
        if (!claimed(notification, claim) || attempt.getCompletedAt() != null) return false;
        boolean safeTransportFailure = failure.deliveryCertainty() == HksDeliveryCertainty.NOT_SENT
                && EnumSet.of(HksSubmissionOutcome.CONNECTION_FAILURE, HksSubmissionOutcome.TLS_ERROR)
                    .contains(failure.outcome());
        boolean mayRetry = safeTransportFailure && notification.getAttemptCount() < properties.getMaxSafeRetryAttempts();
        String decision = mayRetry ? "SAFE_NOT_SENT_RETRY" : "NO_AUTO_RETRY";
        String code = failure.remoteCodes().isEmpty() ? null : failure.remoteCodes().getFirst();
        attempt.complete(Instant.now(), failure.deliveryCertainty(), failure.outcome(), failure.httpStatus(),
                String.join(",", failure.remoteCodes()), null, null, null, null, decision,
                failure.outcome().name(), code);
        HksNotificationStatus previous = notification.getStatus();
        if (mayRetry) {
            notification.retryWait(failure.outcome().name(), code,
                    Instant.now().plus(backoff(notification.getAttemptCount())));
        } else if (failure.deliveryCertainty() == HksDeliveryCertainty.MAY_HAVE_BEEN_SENT) {
            notification.unknownOutcome(failure.outcome().name(), code);
        } else {
            notification.requiresReview(failure.outcome().name(), code, null);
        }
        record(notification, previous, notification.getStatus(), failure.outcome().name(), claim.workerId());
        return true;
    }

    @Transactional
    public int recoverExpired() {
        Instant now = Instant.now();
        int recovered = 0;
        for (HksNotification notification : notifications.expiredClaims(now, properties.getClaimBatchSize())) {
            HksSubmissionAttempt attempt = attempts.findForUpdate(notification.getId(), notification.getAttemptCount(),
                    notification.getOrganization().getId()).orElseThrow();
            if (attempt.getCompletedAt() != null) continue;
            boolean dispatchStarted = attempt.getDispatchStartedAt() != null;
            attempt.complete(now, dispatchStarted ? HksDeliveryCertainty.MAY_HAVE_BEEN_SENT : HksDeliveryCertainty.NOT_SENT,
                    HksSubmissionOutcome.WORKER_CRASH, null, null, null, null, null, null,
                    dispatchStarted ? "NO_AUTO_RETRY" : "SAFE_BEFORE_DISPATCH_RECOVERY", "WORKER_CRASH", null);
            HksNotificationStatus previous = notification.getStatus();
            if (dispatchStarted) notification.unknownOutcome("WORKER_CRASH", null);
            else notification.recoverBeforeDispatch(now);
            record(notification, previous, notification.getStatus(), "WORKER_CRASH", attempt.getWorkerId());
            recovered++;
        }
        return recovered;
    }

    private HksNotification locked(Claim claim) {
        return notifications.findForUpdate(claim.notificationId(), claim.organizationId())
                .orElseThrow(HksResourceNotFoundException::new);
    }
    private HksSubmissionAttempt attempt(Claim claim) {
        return attempts.findForUpdate(claim.notificationId(), claim.attemptNumber(), claim.organizationId())
                .orElseThrow(HksResourceNotFoundException::new);
    }
    private static boolean claimed(HksNotification value, Claim claim) {
        return value.getStatus() == HksNotificationStatus.SENDING
                && Objects.equals(value.getClaimToken(), claim.token())
                && Objects.equals(value.getAccount().getId(), claim.accountId())
                && value.getAttemptCount() == claim.attemptNumber();
    }
    private static boolean leaseActive(HksNotification value) {
        return value.getLeaseUntil() != null && value.getLeaseUntil().isAfter(Instant.now());
    }
    /**
     * Phase 5D re-check performed fresh at every dispatch attempt (never trusted from creation
     * time alone): closes the window where an allocation was CONFIRMED with full physical evidence
     * when its DRAFT notification was created, but the underlying sale was cancelled afterward -
     * {@code HksKunyeAllocationService.reverse()} - before this notification ever reached actual
     * transmission. A reversed sale must never silently ride an already-queued original outbound
     * notification through to HKS. Re-verifies tenant scope, account match, CONFIRMED status and
     * the FULL recorded binding quantity - not merely that a binding row still exists - exactly
     * mirroring the creation-time check in {@code HksNotificationService.source()}.
     *
     * <p>Reads the allocation via {@code findForUpdate} - the same PESSIMISTIC_WRITE lock
     * {@code HksKunyeAllocationService.reverse()} takes on its own row - rather than a plain read,
     * so this call is always fully serialized against a concurrent reversal instead of racing an
     * unlocked snapshot. Called from both {@link #prepare} (an early, cheap filter) and, most
     * importantly, {@link #markDispatchStarted} (the last transactional boundary before the actual
     * network call).</p>
     */
    private boolean saleSourceNoLongerEligible(HksNotification notification) {
        if (notification.getSourceType() != HksNotificationSourceType.SALE_KUNYE_ALLOCATION) return false;
        UUID organizationId = notification.getOrganization().getId();
        Optional<HksKunyeAllocation> allocation = kunyeAllocations.findForUpdate(
                notification.getSourceId(), organizationId);
        if (allocation.isEmpty()) return true;
        HksKunyeAllocation value = allocation.get();
        if (!value.getAccount().getId().equals(notification.getAccount().getId())) return true;
        if (value.getStatus() != HksKunyeAllocationStatus.CONFIRMED) return true;
        Sale sale = sales.findByIdForUpdate(value.getSaleItem().getSale().getId()).orElse(null);
        if (sale == null || !organizationId.equals(sale.getOrganization().getId())
                || sale.getStatus() != SaleStatus.COMPLETED) return true;
        BigDecimal bound = kunyeAllocationBindings.sumBoundQuantityForAllocation(organizationId, value.getId());
        return bound.compareTo(value.getAllocatedQuantity()) < 0;
    }

    private static boolean mappingChanged(HksNotification value) {
        HksProductMapping product = value.getProductMapping();
        if (product != null && (value.getProductMappingVersion() != product.getVersion()
                || product.getStatus() != HksProductMappingStatus.APPROVED)) return true;
        HksWorkplaceMapping workplace = value.getWorkplaceMapping();
        return workplace != null && (value.getWorkplaceMappingVersion() != workplace.getVersion()
                || !workplace.isActive() || workplace.getVerificationStatus() != HksWorkplaceVerificationStatus.APPROVED);
    }
    private Duration backoff(int attemptNumber) {
        long base = properties.getBaseRetryDelay().toMillis();
        long maximum = properties.getMaxRetryDelay().toMillis();
        long factor = 1L << Math.min(20, Math.max(0, attemptNumber - 1));
        return Duration.ofMillis(Math.min(maximum, base > maximum / factor ? maximum : base * factor));
    }
    private void record(HksNotification value, HksNotificationStatus from, HksNotificationStatus to,
                        String category, String worker) {
        history.save(new HksNotificationStatusHistory(value.getOrganization(), value, from, to, category,
                null, value.getAttemptCount(), null, worker, Instant.now()));
    }

    public record Claim(UUID organizationId, UUID accountId, UUID notificationId, int attemptNumber,
                        UUID token, String workerId) {}
    public record DispatchSnapshot(Claim claim, EncryptedHksSubmissionPayload encrypted,
                                   String payloadHash, short payloadSchemaVersion) {}
}
