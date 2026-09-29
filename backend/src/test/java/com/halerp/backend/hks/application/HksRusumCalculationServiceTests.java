package com.halerp.backend.hks.application;

import com.halerp.backend.hks.domain.*;
import com.halerp.backend.hks.integration.security.HksSubmissionPayloadVault;
import com.halerp.backend.hks.persistence.*;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.product.domain.OfficialProduct;
import com.halerp.backend.product.domain.OfficialProductVariant;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.sale.domain.SaleItem;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Phase 5E: local hal rüsumu calculation for a SALE_KUNYE_ALLOCATION bildirim. Every legally
 * material input that cannot be resolved from already-verified data (bildirim-type classification,
 * in-hal/outside-hal location, an effective rate, a genuine positive wholesale price, resolved
 * lab-analysis eligibility) must fail closed to NEEDS_REVIEW - never a guessed default. See
 * HksRusumCalculationService and 5957 sayılı Kanun m.4, m.8; Yönetmelik m.40-45.
 */
class HksRusumCalculationServiceTests {
    private final HksRusumAssessmentRepository assessments = mock(HksRusumAssessmentRepository.class);
    private final HksRusumRateScheduleRepository rateSchedules = mock(HksRusumRateScheduleRepository.class);
    private final HksRusumNotificationTypeClassificationRepository classifications =
            mock(HksRusumNotificationTypeClassificationRepository.class);
    private final HksReferenceEntryRepository references = mock(HksReferenceEntryRepository.class);
    private final HksNotificationRepository notifications = mock(HksNotificationRepository.class);
    private final HksSubmissionPayloadVault payloadVault = mock(HksSubmissionPayloadVault.class);
    private final HksRusumCalculationService service = new HksRusumCalculationService(
            assessments, rateSchedules, classifications, references, notifications, payloadVault);

    private final UUID organizationId = UUID.randomUUID();
    private final UUID accountId = UUID.randomUUID();
    private final Organization organization = mock(Organization.class);
    private final HksAccount account = mock(HksAccount.class);
    private final HksKunyeAllocation allocation = mock(HksKunyeAllocation.class);
    private final HksProductMapping productMapping = mock(HksProductMapping.class);
    private final HksNotification inputNotification = mock(HksNotification.class);
    private final Product physicalProduct = mock(Product.class);
    private final OfficialProduct officialProduct = mock(OfficialProduct.class);
    private final OfficialProductVariant officialVariant = mock(OfficialProductVariant.class);
    private final UUID allocationId = UUID.randomUUID();

    {
        when(organization.getId()).thenReturn(organizationId);
        when(account.getId()).thenReturn(accountId);
        when(account.getOrganization()).thenReturn(organization);
        when(allocation.getId()).thenReturn(allocationId);
        when(allocation.getOrganization()).thenReturn(organization);
        when(allocation.getAccount()).thenReturn(account);
        when(productMapping.getId()).thenReturn(UUID.randomUUID());
        when(productMapping.getHksProductId()).thenReturn("1");
        when(productMapping.getHksVarietyId()).thenReturn("");
        when(productMapping.getHksQuantityUnitId()).thenReturn("2");
        when(productMapping.getOfficialProduct()).thenReturn(officialProduct);
        when(productMapping.getOfficialVariant()).thenReturn(officialVariant);
        when(officialProduct.getId()).thenReturn(UUID.randomUUID());
        when(officialVariant.getId()).thenReturn(UUID.randomUUID());
        when(officialVariant.getProduct()).thenReturn(officialProduct);
        when(physicalProduct.getId()).thenReturn(UUID.randomUUID());
        when(physicalProduct.getOfficialVariant()).thenReturn(officialVariant);
        when(assessments.findByOrganizationIdAndKunyeAllocationId(organizationId, allocationId)).thenReturn(Optional.empty());
        stubSaleItem(new BigDecimal("10.000"), new BigDecimal("100.0000"));
    }

    @Test void unclassifiedBildirimTypeNeedsReview() {
        when(classifications.findByOrganizationIdAndAccountIdAndReferenceExternalId(organizationId, accountId, "99"))
                .thenReturn(Optional.empty());
        when(assessments.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        HksRusumAssessment result = assess(allocation, payload("99"), null);

        assertThat(result.getOutcome()).isEqualTo(HksRusumOutcome.NEEDS_REVIEW);
        assertThat(result.getReviewReason()).contains("99");
        verifyNoInteractions(rateSchedules, references);
    }

    @Test void verifiedExemptClassificationIsNotApplicableAndComputesNothing() {
        HksRusumNotificationTypeClassification mapping = classification(HksRusumTransactionClassification.EXEMPT_EXPORT);
        when(classifications.findByOrganizationIdAndAccountIdAndReferenceExternalId(organizationId, accountId, "5"))
                .thenReturn(Optional.of(mapping));
        when(assessments.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        HksRusumAssessment result = assess(allocation, payload("5"), null);

        assertThat(result.getOutcome()).isEqualTo(HksRusumOutcome.NOT_APPLICABLE);
        assertThat(result.getExemptionReason()).isEqualTo(HksRusumTransactionClassification.EXEMPT_EXPORT);
        assertThat(result.getCalculatedAmount()).isNull();
        verifyNoInteractions(rateSchedules, references);
    }

    @Test void taxableWithAnalysisDeclaredNeedsReview() {
        // Yönetmelik m.44/8: the halved rate depends on lab results submitted within 5 business
        // days, which HAL ERP never tracks - so a bildirim that declared analysis must never reach
        // a final CALCULATED outcome, even when workplace/rate would otherwise resolve cleanly (a
        // null workplace here proves the check fires before workplace/location/rate are even read).
        stubTaxable("1");
        when(assessments.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        HksRusumAssessment result = assess(allocation, payload("1", true), null);

        assertThat(result.getOutcome()).isEqualTo(HksRusumOutcome.NEEDS_REVIEW);
        assertThat(result.getReviewReason()).containsIgnoringCase("analysis");
        verifyNoInteractions(rateSchedules, references);
    }

    @Test void taxableWithoutWorkplaceMappingNeedsReview() {
        stubTaxable("1");
        when(assessments.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        HksRusumAssessment result = assess(allocation, payload("1"), null);

        assertThat(result.getOutcome()).isEqualTo(HksRusumOutcome.NEEDS_REVIEW);
        assertThat(result.getReviewReason()).contains("workplace mapping");
        verifyNoInteractions(rateSchedules);
    }

    @Test void taxableWithUnverifiedWorkplaceNeedsReviewInsteadOfAssumingOutsideHall() {
        stubTaxable("1");
        HksWorkplaceMapping workplace = mock(HksWorkplaceMapping.class);
        when(workplace.getId()).thenReturn(UUID.randomUUID());
        when(workplace.getExternalId()).thenReturn("WP-UNKNOWN");
        when(workplace.getExternalWorkplaceType()).thenReturn("DEPO");
        when(workplace.getRemoteVerificationStatus()).thenReturn(HksRemoteVerificationStatus.NOT_CHECKED);
        when(assessments.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        HksRusumAssessment result = assess(allocation, payload("1"), workplace);

        assertThat(result.getOutcome()).isEqualTo(HksRusumOutcome.NEEDS_REVIEW);
        assertThat(result.getReviewReason()).containsIgnoringCase("location classification");
        verifyNoInteractions(rateSchedules);
    }

    @Test void taxableWithNoEffectiveRateNeedsReview() {
        stubTaxable("1");
        HksWorkplaceMapping workplace = mock(HksWorkplaceMapping.class);
        when(workplace.getExternalId()).thenReturn("WP-1");
        stubObservedWorkplace(workplace, "HAL_ICI_ISYERI");
        when(references.existsByOrganizationIdAndAccountIdAndDatasetAndExternalIdAndParentExternalIdAndCurrentlyObservedTrue(
                organizationId, accountId, "HAL_ICI_ISYERI", "WP-1", "")).thenReturn(true);
        when(rateSchedules.findEffectiveOn(eq(HksRusumSaleLocation.IN_HALL), any())).thenReturn(Optional.empty());
        when(assessments.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        HksRusumAssessment result = assess(allocation, payload("1"), workplace);

        assertThat(result.getOutcome()).isEqualTo(HksRusumOutcome.NEEDS_REVIEW);
        assertThat(result.getReviewReason()).contains("IN_HALL");
    }

    @Test void taxableWithNonPositiveUnitPriceNeedsReview() {
        stubTaxable("1");
        HksWorkplaceMapping workplace = mock(HksWorkplaceMapping.class);
        when(workplace.getExternalId()).thenReturn("WP-1");
        stubObservedWorkplace(workplace, "HAL_ICI_ISYERI");
        when(references.existsByOrganizationIdAndAccountIdAndDatasetAndExternalIdAndParentExternalIdAndCurrentlyObservedTrue(
                organizationId, accountId, "HAL_ICI_ISYERI", "WP-1", "")).thenReturn(true);
        when(rateSchedules.findEffectiveOn(eq(HksRusumSaleLocation.IN_HALL), any())).thenReturn(Optional.of(rate(HksRusumSaleLocation.IN_HALL, "1.0000")));
        stubSaleItem(new BigDecimal("10.000"), BigDecimal.ZERO);
        when(assessments.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        HksRusumAssessment result = assess(allocation, payload("1"), workplace);

        assertThat(result.getOutcome()).isEqualTo(HksRusumOutcome.NEEDS_REVIEW);
        assertThat(result.getReviewReason()).contains("unit price");
    }

    @Test void taxableInHallCalculatesUsingTheInHallRate() {
        stubTaxable("1");
        HksWorkplaceMapping workplace = mock(HksWorkplaceMapping.class);
        when(workplace.getExternalId()).thenReturn("WP-1");
        stubObservedWorkplace(workplace, "HAL_ICI_ISYERI");
        when(references.existsByOrganizationIdAndAccountIdAndDatasetAndExternalIdAndParentExternalIdAndCurrentlyObservedTrue(
                organizationId, accountId, "HAL_ICI_ISYERI", "WP-1", "")).thenReturn(true);
        HksRusumRateSchedule rate = rate(HksRusumSaleLocation.IN_HALL, "1.0000");
        when(rateSchedules.findEffectiveOn(eq(HksRusumSaleLocation.IN_HALL), any())).thenReturn(Optional.of(rate));
        stubSaleItem(new BigDecimal("10.000"), new BigDecimal("100.0000"));
        when(assessments.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        HksRusumAssessment result = assess(allocation, payload("1"), workplace);

        assertThat(result.getOutcome()).isEqualTo(HksRusumOutcome.CALCULATED);
        assertThat(result.getSaleLocation()).isEqualTo(HksRusumSaleLocation.IN_HALL);
        // basis = 10 * 100.00 = 1000.00 ; amount = 1000.00 * 1.00% = 10.00
        assertThat(result.getTaxableBaseAmount()).isEqualByComparingTo("1000.00");
        assertThat(result.getCalculatedAmount()).isEqualByComparingTo("10.00");
        // Verified negative determination (analysis was never declared), not absent evidence.
        assertThat(result.getLabDiscountEvaluated()).isTrue();
    }

    @Test void taxableOutsideHallUsesTheOutsideHallRateOnlyForAnObservedOutsideWorkplace() {
        stubTaxable("1");
        HksWorkplaceMapping workplace = mock(HksWorkplaceMapping.class);
        when(workplace.getExternalId()).thenReturn("WP-9");
        stubObservedWorkplace(workplace, "DEPO");
        when(references.existsByOrganizationIdAndAccountIdAndDatasetAndExternalIdAndParentExternalIdAndCurrentlyObservedTrue(
                organizationId, accountId, "HAL_ICI_ISYERI", "WP-9", "")).thenReturn(false);
        HksRusumRateSchedule rate = rate(HksRusumSaleLocation.OUTSIDE_HALL, "2.0000");
        when(rateSchedules.findEffectiveOn(eq(HksRusumSaleLocation.OUTSIDE_HALL), any())).thenReturn(Optional.of(rate));
        stubSaleItem(new BigDecimal("10.000"), new BigDecimal("100.0000"));
        when(assessments.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        HksRusumAssessment result = assess(allocation, payload("1"), workplace);

        assertThat(result.getOutcome()).isEqualTo(HksRusumOutcome.CALCULATED);
        assertThat(result.getSaleLocation()).isEqualTo(HksRusumSaleLocation.OUTSIDE_HALL);
        assertThat(result.getCalculatedAmount()).isEqualByComparingTo("20.00");
    }

    @Test void twoAllocationsOfTheSameSaleItemAreTaxedIndependentlyOnTheirOwnQuantity() {
        // Uniqueness is per-allocation, not per-sale-item: this is correct proportional taxation of
        // two distinct quantities, never a double count of the same physical goods (Phase 5C's
        // HksKunyeAllocationLotBinding ledger is what actually guarantees the two allocations cannot
        // both claim the same physical unit - see HksRusumAssessment's class javadoc).
        stubTaxable("1");
        HksWorkplaceMapping workplace = mock(HksWorkplaceMapping.class);
        when(workplace.getExternalId()).thenReturn("WP-1");
        stubObservedWorkplace(workplace, "HAL_ICI_ISYERI");
        when(references.existsByOrganizationIdAndAccountIdAndDatasetAndExternalIdAndParentExternalIdAndCurrentlyObservedTrue(
                organizationId, accountId, "HAL_ICI_ISYERI", "WP-1", "")).thenReturn(true);
        when(rateSchedules.findEffectiveOn(eq(HksRusumSaleLocation.IN_HALL), any()))
                .thenReturn(Optional.of(rate(HksRusumSaleLocation.IN_HALL, "1.0000")));
        when(assessments.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        SaleItem sharedSaleItem = mock(SaleItem.class);
        when(sharedSaleItem.getUnitPrice()).thenReturn(new BigDecimal("100.0000"));
        HksKunyeAllocation otherAllocation = mock(HksKunyeAllocation.class);
        UUID otherAllocationId = UUID.randomUUID();
        when(otherAllocation.getId()).thenReturn(otherAllocationId);
        when(otherAllocation.getOrganization()).thenReturn(organization);
        when(otherAllocation.getAccount()).thenReturn(account);
        when(otherAllocation.getSaleItem()).thenReturn(sharedSaleItem);
        when(otherAllocation.getAllocatedQuantity()).thenReturn(new BigDecimal("4.000"));
        when(allocation.getSaleItem()).thenReturn(sharedSaleItem);
        when(allocation.getAllocatedQuantity()).thenReturn(new BigDecimal("6.000"));
        when(assessments.findByOrganizationIdAndKunyeAllocationId(organizationId, otherAllocationId)).thenReturn(Optional.empty());

        when(sharedSaleItem.getProduct()).thenReturn(physicalProduct);
        when(sharedSaleItem.getId()).thenReturn(UUID.randomUUID());
        HksRusumAssessment first = assess(allocation, payload("1"), workplace);
        HksRusumAssessment second = assess(otherAllocation, payload("1"), workplace);

        assertThat(first.getTaxableBaseAmount()).isEqualByComparingTo("600.00");
        assertThat(second.getTaxableBaseAmount()).isEqualByComparingTo("400.00");
    }

    @Test void anAllocationAlreadyAssessedIsNeverAssessedTwice() {
        HksRusumAssessment existing = mock(HksRusumAssessment.class);
        when(assessments.findByOrganizationIdAndKunyeAllocationId(organizationId, allocationId)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> assess(allocation, payload("1"), null))
                .isInstanceOf(HksConfigurationConflictException.class);

        verify(assessments, never()).save(any());
    }

    @Test void sameFrozenInputsReuseAssessmentButChangedReplacementInputsAreRejected() {
        HksRusumNotificationTypeClassification exempt = classification(HksRusumTransactionClassification.EXEMPT_EXPORT);
        when(classifications.findByOrganizationIdAndAccountIdAndReferenceExternalId(organizationId, accountId, "5"))
                .thenReturn(Optional.of(exempt));
        when(assessments.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        HksRusumAssessment first = assess(allocation, payload("5"), null);
        when(assessments.findByOrganizationIdAndKunyeAllocationId(organizationId, allocationId))
                .thenReturn(Optional.of(first));

        assertThat(assess(allocation, payload("5"), null)).isSameAs(first);
        assertThatThrownBy(() -> assess(allocation, payload("6"), null))
                .isInstanceOf(HksConfigurationConflictException.class);
        assertThat(first.getInputNotification()).isSameAs(inputNotification);
        assertThat(first.getInputEvidenceHash()).hasSize(64);
        verify(assessments, times(1)).save(any());
    }

    @Test void reversingTwiceIsIdempotent() {
        HksRusumAssessment assessment = HksRusumAssessment.needsReview(organization, account, allocation, "pending");
        when(assessments.findForUpdateByKunyeAllocationId(allocationId, organizationId)).thenReturn(Optional.of(assessment));

        Instant now = Instant.now();
        service.reverseForAllocation(organizationId, allocationId, "sale cancelled", now);
        service.reverseForAllocation(organizationId, allocationId, "sale cancelled again", now.plusSeconds(1));

        assertThat(assessment.getStatus()).isEqualTo(HksRusumAssessmentStatus.REVERSED);
        assertThat(assessment.getReversalReason()).isEqualTo("sale cancelled");
        assertThat(assessment.getReversedAt()).isEqualTo(now);
    }

    @Test void reversalIsSafeWhenNoLiveNotificationExists() {
        HksRusumAssessment assessment = HksRusumAssessment.needsReview(organization, account, allocation, "pending");
        when(assessments.findForUpdateByKunyeAllocationId(allocationId, organizationId)).thenReturn(Optional.of(assessment));
        when(notifications.findByOrganizationIdAndSourceTypeAndSourceIdAndStatusNot(
                organizationId, HksNotificationSourceType.SALE_KUNYE_ALLOCATION, allocationId, HksNotificationStatus.CANCELLED_BEFORE_SEND))
                .thenReturn(Optional.empty());

        service.reverseForAllocation(organizationId, allocationId, "sale cancelled", Instant.now());

        assertThat(assessment.getStatus()).isEqualTo(HksRusumAssessmentStatus.REVERSED);
    }

    @Test void reversalIsSafeWhenTheLiveNotificationNeverReachedAnUncertainOrAcceptedState() {
        HksRusumAssessment assessment = HksRusumAssessment.needsReview(organization, account, allocation, "pending");
        when(assessments.findForUpdateByKunyeAllocationId(allocationId, organizationId)).thenReturn(Optional.of(assessment));
        HksNotification notification = mock(HksNotification.class);
        when(notification.getStatus()).thenReturn(HksNotificationStatus.RETRY_WAIT);
        when(notifications.findByOrganizationIdAndSourceTypeAndSourceIdAndStatusNot(
                organizationId, HksNotificationSourceType.SALE_KUNYE_ALLOCATION, allocationId, HksNotificationStatus.CANCELLED_BEFORE_SEND))
                .thenReturn(Optional.of(notification));

        service.reverseForAllocation(organizationId, allocationId, "sale cancelled", Instant.now());

        assertThat(assessment.getStatus()).isEqualTo(HksRusumAssessmentStatus.REVERSED);
    }

    @Test void reversalRequiresReviewWhenTheLiveNotificationIsConfirmed() {
        assertReversalNeedsReview(HksNotificationStatus.CONFIRMED);
    }

    @Test void reversalRequiresReviewWhenTheLiveNotificationOutcomeIsUnknown() {
        assertReversalNeedsReview(HksNotificationStatus.UNKNOWN_OUTCOME);
    }

    @Test void reversalRequiresReviewWhenTheLiveNotificationIsStillSending() {
        // A network call may be in flight right now with no open transaction to serialize against.
        assertReversalNeedsReview(HksNotificationStatus.SENDING);
    }

    @Test void reversalRequiresReviewWhenTheLiveNotificationRequiresReview() {
        // REQUIRES_REVIEW can itself be entered from UNKNOWN_OUTCOME - not provably safe.
        assertReversalNeedsReview(HksNotificationStatus.REQUIRES_REVIEW);
    }

    private void assertReversalNeedsReview(HksNotificationStatus liveStatus) {
        HksRusumAssessment assessment = HksRusumAssessment.needsReview(organization, account, allocation, "pending");
        when(assessments.findForUpdateByKunyeAllocationId(allocationId, organizationId)).thenReturn(Optional.of(assessment));
        HksNotification notification = mock(HksNotification.class);
        when(notification.getStatus()).thenReturn(liveStatus);
        when(notifications.findByOrganizationIdAndSourceTypeAndSourceIdAndStatusNot(
                organizationId, HksNotificationSourceType.SALE_KUNYE_ALLOCATION, allocationId, HksNotificationStatus.CANCELLED_BEFORE_SEND))
                .thenReturn(Optional.of(notification));

        service.reverseForAllocation(organizationId, allocationId, "sale cancelled", Instant.now());

        assertThat(assessment.getStatus()).isEqualTo(HksRusumAssessmentStatus.REVERSAL_NEEDS_REVIEW);
        assertThat(assessment.getReversalReason()).contains(liveStatus.name());
    }

    @Test void officialAmountIsRecordedOnceAndNeverOverwritten() {
        HksRusumAssessment assessment = HksRusumAssessment.needsReview(organization, account, allocation, "pending");
        when(assessments.findForUpdateByKunyeAllocationId(allocationId, organizationId)).thenReturn(Optional.of(assessment));
        HksNotification firstNotification = mock(HksNotification.class);
        HksNotification secondNotification = mock(HksNotification.class);

        Instant now = Instant.now();
        service.recordOfficialAmount(organizationId, allocationId, firstNotification, new BigDecimal("12.50"), now);
        service.recordOfficialAmount(organizationId, allocationId, secondNotification, new BigDecimal("999.00"), now.plusSeconds(1));

        assertThat(assessment.getOfficialRusumAmount()).isEqualByComparingTo("12.50");
        assertThat(assessment.getOfficialNotification()).isSameAs(firstNotification);
    }

    @Test void officialAmountIsRecordedEvenWhenNoFigureWasReturned() {
        HksRusumAssessment assessment = HksRusumAssessment.needsReview(organization, account, allocation, "pending");
        when(assessments.findForUpdateByKunyeAllocationId(allocationId, organizationId)).thenReturn(Optional.of(assessment));
        HksNotification notification = mock(HksNotification.class);

        service.recordOfficialAmount(organizationId, allocationId, notification, null, Instant.now());

        assertThat(assessment.getOfficialAmountRecordedAt()).isNotNull();
        assertThat(assessment.getOfficialRusumAmount()).isNull();
    }

    @Test void recomputeReturnsTheOriginalUnchangedWhenStillNeedsReview() {
        HksRusumAssessment current = HksRusumAssessment.needsReview(organization, account, allocation, "was unclassified");
        when(assessments.findForUpdateByKunyeAllocationId(allocationId, organizationId)).thenReturn(Optional.of(current));
        when(assessments.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        HksNotification notification = mock(HksNotification.class);
        EncryptedHksSubmissionPayload encrypted = new EncryptedHksSubmissionPayload(new byte[20], new byte[12], (short) 1, 1);
        when(notification.encryptedPayload()).thenReturn(encrypted);
        when(notification.getPayloadHash()).thenReturn("h".repeat(64));
        when(notification.getPayloadSchemaVersion()).thenReturn((short) 1);
        when(notification.getWorkplaceMapping()).thenReturn(null);
        when(payloadVault.open(encrypted, "h".repeat(64), (short) 1)).thenReturn(payload("1"));
        stubTaxable("1");

        HksRusumAssessment result = service.recompute(organizationId, allocation, notification);

        // TAXABLE but no workplace mapping recorded - still resolves to NEEDS_REVIEW, proving the
        // recompute genuinely re-ran the calculation rather than trivially succeeding.
        assertThat(result.getOutcome()).isEqualTo(HksRusumOutcome.NEEDS_REVIEW);
        assertThat(result).isSameAs(current);
        verify(assessments, never()).save(any());
    }

    @Test void recomputeResolvesInPlaceOnceItActuallySucceeds() {
        HksRusumAssessment current = HksRusumAssessment.needsReview(organization, account, allocation, "was unclassified");
        when(assessments.findForUpdateByKunyeAllocationId(allocationId, organizationId)).thenReturn(Optional.of(current));
        when(assessments.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        HksNotification notification = mock(HksNotification.class);
        EncryptedHksSubmissionPayload encrypted = new EncryptedHksSubmissionPayload(new byte[20], new byte[12], (short) 1, 1);
        when(notification.encryptedPayload()).thenReturn(encrypted);
        when(notification.getPayloadHash()).thenReturn("h".repeat(64));
        when(notification.getPayloadSchemaVersion()).thenReturn((short) 1);
        when(notification.getWorkplaceMapping()).thenReturn(null);
        when(payloadVault.open(encrypted, "h".repeat(64), (short) 1)).thenReturn(payload("5"));
        HksRusumNotificationTypeClassification mapping = classification(HksRusumTransactionClassification.EXEMPT_EXPORT);
        when(classifications.findByOrganizationIdAndAccountIdAndReferenceExternalId(organizationId, accountId, "5"))
                .thenReturn(Optional.of(mapping));

        HksRusumAssessment result = service.recompute(organizationId, allocation, notification);

        assertThat(result).isSameAs(current);
        assertThat(result.getOutcome()).isEqualTo(HksRusumOutcome.NOT_APPLICABLE);
        assertThat(result.getExemptionReason()).isEqualTo(HksRusumTransactionClassification.EXEMPT_EXPORT);
        assertThat(result.getReviewReason()).isNull();
        verify(assessments).save(current);
    }

    @Test void recomputeRejectsAnAlreadySettledAssessment() {
        HksRusumAssessment current = HksRusumAssessment.notApplicable(organization, account, allocation,
                HksRusumTransactionClassification.EXEMPT_EXPORT);
        when(assessments.findForUpdateByKunyeAllocationId(allocationId, organizationId)).thenReturn(Optional.of(current));

        assertThatThrownBy(() -> service.recompute(organizationId, allocation, mock(HksNotification.class)))
                .isInstanceOf(HksInvalidRequestException.class);
        verifyNoInteractions(payloadVault);
    }

    @Test void recomputeRejectsChangedFrozenMappingVersionBeforeDecryptingPayload() {
        HksRusumAssessment currentAssessment = HksRusumAssessment.needsReview(
                organization, account, allocation, "pending");
        when(assessments.findForUpdateByKunyeAllocationId(allocationId, organizationId))
                .thenReturn(Optional.of(currentAssessment));
        HksNotification notification = mock(HksNotification.class);
        HksProductMapping changed = mock(HksProductMapping.class);
        when(notification.getProductMapping()).thenReturn(changed);
        when(notification.getProductMappingVersion()).thenReturn(1L);
        when(changed.getVersion()).thenReturn(2L);

        assertThatThrownBy(() -> service.recompute(organizationId, allocation, notification))
                .isInstanceOf(HksInvalidRequestException.class)
                .hasMessageContaining("mapping evidence changed");

        verifyNoInteractions(payloadVault);
    }

    @Test void recomputeRejectsAReversedAssessment() {
        HksRusumAssessment current = HksRusumAssessment.needsReview(organization, account, allocation, "pending");
        current.reverse("sale cancelled", Instant.now());
        when(assessments.findForUpdateByKunyeAllocationId(allocationId, organizationId)).thenReturn(Optional.of(current));

        assertThatThrownBy(() -> service.recompute(organizationId, allocation, mock(HksNotification.class)))
                .isInstanceOf(HksInvalidRequestException.class);
        verifyNoInteractions(payloadVault);
    }

    private void stubTaxable(String referenceExternalId) {
        HksRusumNotificationTypeClassification mapping = classification(HksRusumTransactionClassification.TAXABLE);
        when(classifications.findByOrganizationIdAndAccountIdAndReferenceExternalId(organizationId, accountId, referenceExternalId))
                .thenReturn(Optional.of(mapping));
    }

    private void stubSaleItem(BigDecimal allocatedQuantity, BigDecimal unitPrice) {
        SaleItem saleItem = mock(SaleItem.class);
        when(saleItem.getId()).thenReturn(UUID.randomUUID());
        when(saleItem.getProduct()).thenReturn(physicalProduct);
        when(saleItem.getUnitPrice()).thenReturn(unitPrice);
        when(allocation.getAllocatedQuantity()).thenReturn(allocatedQuantity);
        when(allocation.getSaleItem()).thenReturn(saleItem);
    }

    private HksRusumNotificationTypeClassification classification(HksRusumTransactionClassification value) {
        HksRusumNotificationTypeClassification mapping = mock(HksRusumNotificationTypeClassification.class);
        when(mapping.getClassification()).thenReturn(value);
        return mapping;
    }

    private HksRusumRateSchedule rate(HksRusumSaleLocation location, String percentage) {
        return new HksRusumRateSchedule(location, new BigDecimal(percentage), new BigDecimal("0.500"),
                LocalDate.of(2012, 7, 7), null, "test citation", "test verification note");
    }

    private HksNotificationPayload payload(String notificationTypeId) {
        return payload(notificationTypeId, false);
    }

    private HksNotificationPayload payload(String notificationTypeId, boolean sendToAnalysis) {
        HksNotificationPayload.Goods goods = new HksNotificationPayload.Goods(
                sendToAnalysis, null, null, "1", BigDecimal.TEN, null, null, "2", null, null, null, null);
        return new HksNotificationPayload(goods, notificationTypeId, null, null, null, null, null);
    }

    private void stubObservedWorkplace(HksWorkplaceMapping workplace, String type) {
        when(workplace.getId()).thenReturn(UUID.randomUUID());
        when(workplace.getExternalWorkplaceType()).thenReturn(type);
        when(workplace.getRemoteVerificationStatus()).thenReturn(HksRemoteVerificationStatus.OBSERVED);
    }

    private HksRusumAssessment assess(HksKunyeAllocation target, HksNotificationPayload payload,
            HksWorkplaceMapping workplace) {
        return service.assessNewAllocationNotification(target, payload, workplace, productMapping, inputNotification);
    }
}
