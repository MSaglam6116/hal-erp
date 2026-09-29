package com.halerp.backend.hks.application;

import com.halerp.backend.hks.domain.*;
import com.halerp.backend.hks.integration.security.HksSubmissionPayloadVault;
import com.halerp.backend.hks.persistence.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.HexFormat;

/**
 * Calculates and maintains the local hal rüsumu (wholesale market fee) assessment for a
 * {@link HksKunyeAllocation}, per 5957 sayılı Kanun m.4, m.8 and Sebze ve Meyve Ticareti ve
 * Toptancı Halleri Hakkında Yönetmelik m.40-45. Every method that is a side effect of another
 * aggregate's own state change (notification creation, allocation reversal, notification
 * confirmation) must run inside the caller's own transaction (see {@link Propagation#MANDATORY}),
 * matching {@code AuditService}'s own convention. {@link #recompute} is the sole entry point that
 * opens its own transaction, since it is invoked directly by an authorized operator action.
 *
 * <p>Never creates or modifies stock, financial movements, or any HKS write payload. Never invents a
 * bildirim-type classification, workplace location or rate: every legally material input that
 * cannot be resolved from already-verified data fails closed to {@link HksRusumOutcome#NEEDS_REVIEW}.
 * See {@link HksRusumAssessment} for why this is a local estimate only, never an official
 * assessment, payment confirmation, or legally confirmed liability.</p>
 */
@Service
public class HksRusumCalculationService {
    /**
     * Notification statuses that prove HKS never received, or conclusively rejected, the bildirim -
     * the only statuses (including "no notification exists at all") under which a local Sale
     * cancellation may safely REVERSE the assessment outright. Every other status (SENDING - a
     * network call may be in flight right now with no open transaction to serialize against;
     * UNKNOWN_OUTCOME; REQUIRES_REVIEW - which can itself be entered from UNKNOWN_OUTCOME; CONFIRMED)
     * means HKS's actual disposition is uncertain or already an acceptance, so reversal must fail
     * closed to manual review instead of erasing a possible official obligation.
     */
    private static final Set<HksNotificationStatus> SAFE_TO_AUTO_REVERSE = EnumSet.of(
            HksNotificationStatus.DRAFT, HksNotificationStatus.READY, HksNotificationStatus.RETRY_WAIT,
            HksNotificationStatus.FAILED_FINAL, HksNotificationStatus.CANCELLED_BEFORE_SEND);

    private final HksRusumAssessmentRepository assessments;
    private final HksRusumRateScheduleRepository rateSchedules;
    private final HksRusumNotificationTypeClassificationRepository classifications;
    private final HksReferenceEntryRepository references;
    private final HksNotificationRepository notifications;
    private final HksSubmissionPayloadVault payloadVault;

    public HksRusumCalculationService(HksRusumAssessmentRepository assessments,
            HksRusumRateScheduleRepository rateSchedules,
            HksRusumNotificationTypeClassificationRepository classifications,
            HksReferenceEntryRepository references, HksNotificationRepository notifications,
            HksSubmissionPayloadVault payloadVault) {
        this.assessments = assessments;
        this.rateSchedules = rateSchedules;
        this.classifications = classifications;
        this.references = references;
        this.notifications = notifications;
        this.payloadVault = payloadVault;
    }

    /**
     * Calculates (or, on retry/resubmission, simply returns) the local hal rüsumu assessment for one
     * allocation's SALE_KUNYE_ALLOCATION bildirim. Must run in the same transaction as the
     * notification's own creation (see {@code HksNotificationService#create}): rüsum liability
     * attaches to completion of the bildirim (Kanun m.44/7), and creation is the earliest point every
     * required input is immutably fixed.
     *
     * <p>Idempotent per-<em>allocation</em>, not merely per-notification: at most one assessment is
     * ever created for the entire lifetime of an allocation (see {@code uk_hks_rusum_assessment_allocation}),
     * including across a CANCELLED_BEFORE_SEND notification later replaced by a fresh one for the
     * same allocation - the fee obligation is tied to the allocation's underlying regulatory event,
     * not to how many notification attempts it took to transmit it.</p>
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public HksRusumAssessment assessNewAllocationNotification(HksKunyeAllocation allocation,
            HksNotificationPayload payload, HksWorkplaceMapping workplaceMapping,
            HksProductMapping productMapping, HksNotification notification) {
        UUID organizationId = allocation.getOrganization().getId();
        HksRusumAssessment candidate = calculate(allocation, payload, workplaceMapping);
        String evidenceHash = inputEvidenceHash(
                allocation, payload, workplaceMapping, productMapping, candidate);
        Optional<HksRusumAssessment> existing = assessments.findByOrganizationIdAndKunyeAllocationId(organizationId, allocation.getId());
        if (existing.isPresent()) {
            if (!evidenceHash.equals(existing.get().getInputEvidenceHash())) {
                throw new HksConfigurationConflictException(
                        "This allocation already has a frozen rüsum assessment from different input evidence");
            }
            return existing.get();
        }
        candidate.bindInputEvidence(notification, evidenceHash);
        return assessments.save(candidate);
    }

    /**
     * Re-derives the local assessment for an allocation whose current assessment is NEEDS_REVIEW,
     * now that (an operator believes) the missing input - almost always a bildirim-type
     * classification - has become available. Authorization is enforced by the caller (see
     * {@code HksRusumAssessmentService#recompute}, which requires ORG_ADMIN).
     *
     * <p>Reuses the notification's own encrypted payload through {@link HksSubmissionPayloadVault},
     * the same application service the real dispatch worker uses ({@code HksSubmissionWorker}) -
     * never a parallel decryption path, and the decrypted payload never leaves this method. The
     * existing row is recalculated <em>in place</em> (see {@link HksRusumAssessment#recalculateFromReview}) -
     * this is a database-enforced, one-time exception to an otherwise-immutable calculation snapshot,
     * only reachable while the row is still NEEDS_REVIEW - never a second recomputation, and never a
     * change to an already-settled CALCULATED or NOT_APPLICABLE row. The prior review reason is lost
     * from this row's own columns by design; the caller ({@code HksRusumAssessmentService#recompute})
     * records it in the audit trail before invoking this, which is where recomputation history is
     * preserved.</p>
     *
     * <p>Idempotent in the sense that matters: repeating this call never creates a duplicate
     * assessment or any financial posting. If the recomputed outcome is still NEEDS_REVIEW, nothing
     * is written and the original row is returned unchanged. If a prior call already succeeded, the
     * assessment is no longer NEEDS_REVIEW and this method rejects the request outright rather than
     * touching an already-settled outcome.</p>
     *
     * @throws HksInvalidRequestException if the current assessment is not ACTIVE and NEEDS_REVIEW
     */
    @Transactional
    public HksRusumAssessment recompute(UUID organizationId, HksKunyeAllocation allocation, HksNotification notification) {
        HksRusumAssessment current = assessments.findForUpdateByKunyeAllocationId(allocation.getId(), organizationId)
                .orElseThrow(() -> new HksInvalidRequestException("No assessment exists yet for this allocation"));
        if (current.getStatus() != HksRusumAssessmentStatus.ACTIVE) {
            throw new HksInvalidRequestException("Only an ACTIVE assessment can be recomputed");
        }
        if (current.getOutcome() != HksRusumOutcome.NEEDS_REVIEW) {
            throw new HksInvalidRequestException("Only a NEEDS_REVIEW assessment can be recomputed");
        }
        if ((notification.getProductMapping() != null
                && notification.getProductMappingVersion() != notification.getProductMapping().getVersion())
                || (notification.getWorkplaceMapping() != null
                && notification.getWorkplaceMappingVersion() != notification.getWorkplaceMapping().getVersion())) {
            throw new HksInvalidRequestException(
                    "Frozen HKS mapping evidence changed; this assessment requires explicit regulatory review");
        }
        HksNotificationPayload payload = payloadVault.open(notification.encryptedPayload(),
                notification.getPayloadHash(), notification.getPayloadSchemaVersion());
        HksRusumAssessment recalculated = calculate(allocation, payload, notification.getWorkplaceMapping());
        if (recalculated.getOutcome() == HksRusumOutcome.NEEDS_REVIEW) {
            // Nothing new was actually learned - no write, no state change, genuinely idempotent.
            return current;
        }
        current.recalculateFromReview(recalculated.getOutcome(), recalculated.getExemptionReason(),
                recalculated.getSaleLocation(), recalculated.getTaxableBaseAmount(), recalculated.getRatePercentage(),
                recalculated.getRateSchedule(), recalculated.getCalculatedAmount(), recalculated.getLabDiscountEvaluated());
        return assessments.save(current);
    }

    /** The actual calculation logic, shared by initial assessment and recomputation. Never persists. */
    private HksRusumAssessment calculate(HksKunyeAllocation allocation, HksNotificationPayload payload,
            HksWorkplaceMapping workplaceMapping) {
        HksAccount account = allocation.getAccount();
        UUID organizationId = allocation.getOrganization().getId();
        String notificationTypeExternalId = payload.notificationTypeId();

        Optional<HksRusumNotificationTypeClassification> mapping = classifications
                .findByOrganizationIdAndAccountIdAndReferenceExternalId(organizationId, account.getId(), notificationTypeExternalId);
        if (mapping.isEmpty()) {
            return HksRusumAssessment.needsReview(allocation.getOrganization(), account, allocation,
                    "No verified hal rüsumu classification is recorded yet for HKS bildirim type reference '"
                            + notificationTypeExternalId + "'; an administrator must classify it before this allocation's "
                            + "rüsum liability can be determined.");
        }
        HksRusumTransactionClassification classification = mapping.get().getClassification();
        if (classification != HksRusumTransactionClassification.TAXABLE) {
            return HksRusumAssessment.notApplicable(allocation.getOrganization(), account, allocation, classification);
        }

        // Kanun m.8/3; Yönetmelik m.44/4,8: the halved rate is available only when analysis was
        // declared AT bildirim time (this flag) AND results are submitted within 5 business days.
        // HAL ERP has no mechanism to track that second, later condition, so a declared-for-analysis
        // bildirim can never be safely finalized here - a full-rate CALCULATED outcome would present
        // a possibly-wrong amount as final. This is genuinely unresolved evidence, not a rate
        // question, so it fails closed to NEEDS_REVIEW rather than guessing either way.
        if (Boolean.TRUE.equals(payload.goods().sendToAnalysis())) {
            return HksRusumAssessment.needsReview(allocation.getOrganization(), account, allocation,
                    "This bildirim declared laboratory analysis (Yönetmelik m.44/4,8); the halved rate applies only "
                            + "if results are submitted within 5 business days, which HAL ERP does not track, so the "
                            + "final amount cannot be determined yet.");
        }

        if (workplaceMapping == null) {
            return HksRusumAssessment.needsReview(allocation.getOrganization(), account, allocation,
                    "No HKS workplace mapping is recorded on this bildirim; in-hal/outside-hal sale location cannot be determined.");
        }
        HksRusumSaleLocation saleLocation = verifiedSaleLocation(workplaceMapping);
        if (saleLocation == null) {
            return HksRusumAssessment.needsReview(allocation.getOrganization(), account, allocation,
                    "The HKS workplace has no unambiguous remotely observed location classification; "
                            + "missing evidence is not proof of an outside-hall sale.");
        }

        LocalDate today = LocalDate.now();
        Optional<HksRusumRateSchedule> rate = rateSchedules.findEffectiveOn(saleLocation, today);
        if (rate.isEmpty()) {
            return HksRusumAssessment.needsReview(allocation.getOrganization(), account, allocation,
                    "No effective hal rüsumu rate is configured for " + saleLocation + " as of " + today + ".");
        }

        // "Toptan satış bedeli" (Yönetmelik m.44/7) requires a genuine, positive, agreed wholesale
        // price. A zero or negative SaleItem.unitPrice (e.g. a data-entry placeholder, an internal
        // transfer, or a corrective/return-style line) is not a valid basis for a legally meaningful
        // amount - fail closed rather than silently compute and present a bogus figure as authoritative.
        BigDecimal unitPrice = allocation.getSaleItem().getUnitPrice();
        if (unitPrice == null || unitPrice.signum() <= 0) {
            return HksRusumAssessment.needsReview(allocation.getOrganization(), account, allocation,
                    "The underlying SaleItem's unit price is not a positive value, so it cannot establish a valid "
                            + "wholesale sale price basis for this bildirim.");
        }

        // Basis is this allocation's own share of the sale item's agreed unit price, never the sale
        // item's full line total (a sale item may be split across multiple künye allocations - see
        // HksKunyeAllocation).
        BigDecimal basis = allocation.getAllocatedQuantity().multiply(unitPrice).setScale(2, RoundingMode.HALF_UP);
        BigDecimal amount = basis.multiply(rate.get().getRatePercentage())
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

        // labDiscountEvaluated=true: reaching this point already confirmed sendToAnalysis was not
        // set, i.e. no lab analysis was declared at bildirim time (Yönetmelik m.44/8) - a genuine,
        // verified negative determination that the halved rate does not apply, not an absence of
        // evidence. The full rate is therefore the correct, final amount, not a guess.
        return HksRusumAssessment.calculated(allocation.getOrganization(), account, allocation,
                saleLocation, basis, rate.get().getRatePercentage(), rate.get(), amount, true);
    }

    private static HksRusumSaleLocation verifiedSaleLocation(HksWorkplaceMapping mapping) {
        if (mapping.getRemoteVerificationStatus() != HksRemoteVerificationStatus.OBSERVED) return null;
        String type = mapping.getExternalWorkplaceType().toUpperCase(java.util.Locale.ROOT)
                .replace('-', '_').replace(' ', '_');
        return switch (type) {
            case "HAL_ICI_ISYERI", "HALICIISYERI" -> HksRusumSaleLocation.IN_HALL;
            case "DEPO", "DEPOLAR", "SUBE", "SUBELER" -> HksRusumSaleLocation.OUTSIDE_HALL;
            default -> null;
        };
    }

    private static String inputEvidenceHash(HksKunyeAllocation allocation, HksNotificationPayload payload,
            HksWorkplaceMapping workplace, HksProductMapping product, HksRusumAssessment calculated) {
        var saleItem = allocation.getSaleItem();
        var physicalProduct = saleItem.getProduct();
        var physicalVariant = physicalProduct.getOfficialVariant();
        String material = String.join("|",
                text(allocation.getId()), decimal(allocation.getAllocatedQuantity()), text(allocation.getAllocatedUnit()),
                text(saleItem.getId()), text(physicalProduct.getId()),
                text(physicalVariant == null ? null : physicalVariant.getId()), decimal(saleItem.getUnitPrice()),
                text(payload.notificationTypeId()), text(payload.goods().sendToAnalysis()),
                text(product.getId()), Long.toString(product.getVersion()), text(product.getHksProductId()),
                text(product.getHksVarietyId()), text(product.getHksQuantityUnitId()),
                text(product.getOfficialProduct().getId()),
                text(product.getOfficialVariant() == null ? null : product.getOfficialVariant().getId()),
                text(workplace == null ? null : workplace.getId()),
                workplace == null ? "" : Long.toString(workplace.getVersion()),
                text(workplace == null ? null : workplace.getExternalWorkplaceType()),
                text(workplace == null ? null : workplace.getExternalId()),
                text(workplace == null ? null : workplace.getRemoteVerificationStatus()),
                text(calculated.getOutcome()), text(calculated.getExemptionReason()),
                text(calculated.getSaleLocation()), decimal(calculated.getTaxableBaseAmount()),
                decimal(calculated.getRatePercentage()),
                text(calculated.getRateSchedule() == null ? null : calculated.getRateSchedule().getId()),
                decimal(calculated.getCalculatedAmount()), text(calculated.getLabDiscountEvaluated()));
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(material.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static String text(Object value) { return value == null ? "" : value.toString(); }
    private static String decimal(BigDecimal value) {
        return value == null ? "" : value.stripTrailingZeros().toPlainString();
    }

    /**
     * Reverses the assessment (if any) tied to this allocation - or, if HKS's disposition of the
     * underlying bildirim is uncertain or already an acceptance, flags it for manual review instead.
     * Idempotent no-op if none exists yet or the assessment is not ACTIVE. Must run in the same
     * transaction as the allocation's own reversal (see {@code HksKunyeAllocationService#reverse}).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void reverseForAllocation(UUID organizationId, UUID kunyeAllocationId, String reason, Instant now) {
        assessments.findForUpdateByKunyeAllocationId(kunyeAllocationId, organizationId).ifPresent(assessment -> {
            if (assessment.getStatus() != HksRusumAssessmentStatus.ACTIVE) return;
            Optional<HksNotification> liveNotification = notifications.findByOrganizationIdAndSourceTypeAndSourceIdAndStatusNot(
                    organizationId, HksNotificationSourceType.SALE_KUNYE_ALLOCATION, kunyeAllocationId,
                    HksNotificationStatus.CANCELLED_BEFORE_SEND);
            if (liveNotification.isPresent() && !SAFE_TO_AUTO_REVERSE.contains(liveNotification.get().getStatus())) {
                assessment.flagReversalNeedsReview("The underlying sale was cancelled while this bildirim's HKS "
                        + "disposition was " + liveNotification.get().getStatus() + " - an official obligation may "
                        + "already exist and no verified official correction/refund process exists; manual review "
                        + "is required before any further action.", now);
                return;
            }
            assessment.reverse(reason, now);
        });
    }

    /**
     * Records the notification's CONFIRMED-response evidence once a SALE_KUNYE_ALLOCATION
     * notification reaches CONFIRMED, regardless of whether a rüsum figure was actually returned -
     * see {@link HksRusumAssessment#recordOfficialAmount}. Never a correction of the local
     * calculation and never a financial posting. Must run in the same transaction as the
     * notification's own confirmation (see {@code HksDispatchTransactions#finishResult}).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordOfficialAmount(UUID organizationId, UUID kunyeAllocationId, HksNotification notification,
            BigDecimal amount, Instant now) {
        assessments.findForUpdateByKunyeAllocationId(kunyeAllocationId, organizationId)
                .ifPresent(assessment -> assessment.recordOfficialAmount(notification, amount, now));
    }
}
