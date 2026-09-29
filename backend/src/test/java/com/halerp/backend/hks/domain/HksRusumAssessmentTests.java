package com.halerp.backend.hks.domain;

import com.halerp.backend.organization.domain.Organization;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class HksRusumAssessmentTests {
    private final UUID organizationId = UUID.randomUUID();
    private final UUID accountId = UUID.randomUUID();
    private final Organization organization = mock(Organization.class);
    private final HksAccount account = mock(HksAccount.class);
    private final HksKunyeAllocation allocation = mock(HksKunyeAllocation.class);

    {
        when(organization.getId()).thenReturn(organizationId);
        when(account.getId()).thenReturn(accountId);
        when(account.getOrganization()).thenReturn(organization);
        when(allocation.getOrganization()).thenReturn(organization);
        when(allocation.getAccount()).thenReturn(account);
    }

    @Test void calculatedRejectsANegativeOrIncompleteSnapshot() {
        HksRusumRateSchedule rate = rate();
        assertThatThrownBy(() -> HksRusumAssessment.calculated(organization, account, allocation,
                HksRusumSaleLocation.IN_HALL, new BigDecimal("-1.00"), new BigDecimal("1.0000"), rate, BigDecimal.TEN, false))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> HksRusumAssessment.calculated(organization, account, allocation,
                null, BigDecimal.TEN, new BigDecimal("1.0000"), rate, BigDecimal.ONE, false))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void calculatedRecordsWhetherTheLabDiscountWasEvaluated() {
        // true is what HksRusumCalculationService actually produces here: a CALCULATED outcome is
        // only ever reached once sendToAnalysis has been confirmed unset, i.e. the halved rate was
        // genuinely verified not to apply - never a guess. The domain method itself stays permissive
        // (accepting either value) for entity-level flexibility/tests; the service is what enforces
        // the real-world invariant.
        HksRusumAssessment assessment = HksRusumAssessment.calculated(organization, account, allocation,
                HksRusumSaleLocation.IN_HALL, BigDecimal.TEN, new BigDecimal("1.0000"), rate(), BigDecimal.ONE, true);

        assertThat(assessment.getLabDiscountEvaluated()).isTrue();
    }

    @Test void notApplicableRejectsTaxableAsAnExemptionReason() {
        assertThatThrownBy(() -> HksRusumAssessment.notApplicable(organization, account, allocation,
                HksRusumTransactionClassification.TAXABLE))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void needsReviewRequiresANonBlankReason() {
        assertThatThrownBy(() -> HksRusumAssessment.needsReview(organization, account, allocation, " "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void tenantMismatchIsRejected() {
        Organization otherOrganization = mock(Organization.class);
        when(otherOrganization.getId()).thenReturn(UUID.randomUUID());
        assertThatThrownBy(() -> HksRusumAssessment.needsReview(otherOrganization, account, allocation, "reason"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void reverseIsIdempotentAndPreservesTheFirstReason() {
        HksRusumAssessment assessment = HksRusumAssessment.needsReview(organization, account, allocation, "pending");
        Instant first = Instant.now();

        assessment.reverse("sale cancelled", first);
        assessment.reverse("a different later reason", first.plusSeconds(60));

        assertThat(assessment.getStatus()).isEqualTo(HksRusumAssessmentStatus.REVERSED);
        assertThat(assessment.getReversalReason()).isEqualTo("sale cancelled");
        assertThat(assessment.getReversedAt()).isEqualTo(first);
    }

    @Test void recordOfficialAmountIsIdempotentAndPreservesTheFirstValue() {
        HksRusumAssessment assessment = HksRusumAssessment.needsReview(organization, account, allocation, "pending");
        HksNotification first = mock(HksNotification.class);
        HksNotification second = mock(HksNotification.class);
        Instant now = Instant.now();

        assessment.recordOfficialAmount(first, new BigDecimal("5.00"), now);
        assessment.recordOfficialAmount(second, new BigDecimal("999.00"), now.plusSeconds(1));

        assertThat(assessment.getOfficialNotification()).isSameAs(first);
        assertThat(assessment.getOfficialRusumAmount()).isEqualByComparingTo("5.00");
    }

    @Test void inputEvidenceCanBeFrozenOnlyOnce() {
        HksRusumAssessment assessment = HksRusumAssessment.needsReview(organization, account, allocation, "pending");
        HksNotification notification = mock(HksNotification.class);
        assessment.bindInputEvidence(notification, "a".repeat(64));

        assertThat(assessment.getInputNotification()).isSameAs(notification);
        assertThat(assessment.getInputEvidenceHash()).isEqualTo("a".repeat(64));
        assertThatThrownBy(() -> assessment.bindInputEvidence(mock(HksNotification.class), "b".repeat(64)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test void recordOfficialAmountStillRecordsConfirmationEvenWithNoReturnedFigure() {
        // HKS confirming receipt does not guarantee a rüsum figure comes back; the confirmation
        // itself must still be recorded so a later reversal knows an official outcome exists.
        HksRusumAssessment assessment = HksRusumAssessment.needsReview(organization, account, allocation, "pending");
        HksNotification notification = mock(HksNotification.class);
        Instant now = Instant.now();

        assessment.recordOfficialAmount(notification, null, now);

        assertThat(assessment.getOfficialAmountRecordedAt()).isEqualTo(now);
        assertThat(assessment.getOfficialNotification()).isSameAs(notification);
        assertThat(assessment.getOfficialRusumAmount()).isNull();
    }

    @Test void flagReversalNeedsReviewIsIdempotentAndBlocksOrdinaryReverse() {
        HksRusumAssessment assessment = HksRusumAssessment.needsReview(organization, account, allocation, "pending");
        Instant now = Instant.now();

        assessment.flagReversalNeedsReview("official outcome uncertain", now);
        assessment.flagReversalNeedsReview("a different later reason", now.plusSeconds(60));

        assertThat(assessment.getStatus()).isEqualTo(HksRusumAssessmentStatus.REVERSAL_NEEDS_REVIEW);
        assertThat(assessment.getReversalReason()).isEqualTo("official outcome uncertain");
        assertThatThrownBy(() -> assessment.reverse("sale cancelled", now))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test void reverseRejectsAnAssessmentAlreadyFlaggedForReview() {
        HksRusumAssessment assessment = HksRusumAssessment.needsReview(organization, account, allocation, "pending");
        assessment.flagReversalNeedsReview("official outcome uncertain", Instant.now());

        assertThatThrownBy(() -> assessment.reverse("sale cancelled", Instant.now()))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test void recalculateFromReviewResolvesToCalculatedExactlyOnce() {
        HksRusumAssessment assessment = HksRusumAssessment.needsReview(organization, account, allocation, "pending");
        HksRusumRateSchedule rate = rate();

        assessment.recalculateFromReview(HksRusumOutcome.CALCULATED, null, HksRusumSaleLocation.IN_HALL,
                new BigDecimal("1000.00"), new BigDecimal("1.0000"), rate, new BigDecimal("10.00"), false);

        assertThat(assessment.getOutcome()).isEqualTo(HksRusumOutcome.CALCULATED);
        assertThat(assessment.getReviewReason()).isNull();
        assertThat(assessment.getCalculatedAmount()).isEqualByComparingTo("10.00");

        assertThatThrownBy(() -> assessment.recalculateFromReview(HksRusumOutcome.NOT_APPLICABLE,
                HksRusumTransactionClassification.EXEMPT_EXPORT, null, null, null, null, null, null))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test void recalculateFromReviewResolvesToNotApplicable() {
        HksRusumAssessment assessment = HksRusumAssessment.needsReview(organization, account, allocation, "pending");

        assessment.recalculateFromReview(HksRusumOutcome.NOT_APPLICABLE, HksRusumTransactionClassification.EXEMPT_EXPORT,
                null, null, null, null, null, null);

        assertThat(assessment.getOutcome()).isEqualTo(HksRusumOutcome.NOT_APPLICABLE);
        assertThat(assessment.getExemptionReason()).isEqualTo(HksRusumTransactionClassification.EXEMPT_EXPORT);
        assertThat(assessment.getCalculatedAmount()).isNull();
    }

    @Test void recalculateFromReviewRejectsAnAlreadySettledAssessment() {
        HksRusumAssessment assessment = HksRusumAssessment.notApplicable(organization, account, allocation,
                HksRusumTransactionClassification.EXEMPT_EXPORT);

        assertThatThrownBy(() -> assessment.recalculateFromReview(HksRusumOutcome.NOT_APPLICABLE,
                HksRusumTransactionClassification.EXEMPT_INDUSTRIAL_USE, null, null, null, null, null, null))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test void recalculateFromReviewRejectsStayingNeedsReview() {
        HksRusumAssessment assessment = HksRusumAssessment.needsReview(organization, account, allocation, "pending");

        assertThatThrownBy(() -> assessment.recalculateFromReview(HksRusumOutcome.NEEDS_REVIEW, null, null, null, null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void recalculateFromReviewRejectsAReversedAssessment() {
        HksRusumAssessment assessment = HksRusumAssessment.needsReview(organization, account, allocation, "pending");
        assessment.reverse("sale cancelled", Instant.now());

        assertThatThrownBy(() -> assessment.recalculateFromReview(HksRusumOutcome.NOT_APPLICABLE,
                HksRusumTransactionClassification.EXEMPT_EXPORT, null, null, null, null, null, null))
                .isInstanceOf(IllegalStateException.class);
    }

    private HksRusumRateSchedule rate() {
        return new HksRusumRateSchedule(HksRusumSaleLocation.IN_HALL, new BigDecimal("1.0000"),
                new BigDecimal("0.500"), LocalDate.of(2012, 7, 7), null, "citation", "test verification note");
    }
}
