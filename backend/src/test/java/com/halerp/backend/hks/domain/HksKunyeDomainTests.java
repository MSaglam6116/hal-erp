package com.halerp.backend.hks.domain;

import com.halerp.backend.organization.domain.Organization;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Phase 5A domain-level invariants for HksKunye identity, provenance and conflict handling. */
class HksKunyeDomainTests {

    @Test void constructorRejectsCrossTenantAccount() {
        Organization organization = organization(UUID.randomUUID());
        HksAccount account = account(organization(UUID.randomUUID()));
        assertThatThrownBy(() -> new HksKunye(organization, account, "K-1", "URUNLER", Instant.now()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void recordObservationRejectsCrossTenantEvidence() {
        Organization organization = organization(UUID.randomUUID());
        HksAccount account = account(organization);
        HksKunye kunye = new HksKunye(organization, account, "K-1", "URUNLER", Instant.now());
        HksIncomingObservation foreign = observation(organization(UUID.randomUUID()), account(organization(UUID.randomUUID())),
                "K-1", "URUNLER", Instant.now(), null, null, null, null, null);
        assertThatThrownBy(() -> kunye.recordObservation(foreign)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test void requireSameTenantRejectsRatherThanThrowingNpeWhenAccountIdentityIsMissing() {
        // Regression for HksKunye.requireSameTenant: a missing/null account id must never NPE and
        // must never be treated as a tenant match, even against itself.
        Organization organization = organization(UUID.randomUUID());
        HksAccount accountWithNullId = mock(HksAccount.class);
        when(accountWithNullId.getOrganization()).thenReturn(organization);
        HksKunye kunye = new HksKunye(organization, accountWithNullId, "K-1", "URUNLER", Instant.now());
        HksIncomingObservation observation = observation(organization, accountWithNullId, "K-1", "URUNLER", Instant.now(),
                null, null, null, null, null);
        assertThatThrownBy(() -> kunye.recordObservation(observation))
                .isInstanceOf(IllegalArgumentException.class)
                .isNotInstanceOf(NullPointerException.class);
    }

    @Test void recordObservationRejectsMismatchedExternalKunyeNo() {
        Organization organization = organization(UUID.randomUUID());
        HksAccount account = account(organization);
        HksKunye kunye = new HksKunye(organization, account, "K-1", "URUNLER", Instant.now());
        HksIncomingObservation mismatched = observation(organization, account, "K-2", "URUNLER", Instant.now(),
                null, null, null, null, null);
        assertThatThrownBy(() -> kunye.recordObservation(mismatched)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test void firstDiscoveryObservationIsPreservedAcrossRepeatedObservations() {
        Organization organization = organization(UUID.randomUUID());
        HksAccount account = account(organization);
        Instant t1 = Instant.parse("2026-01-01T00:00:00Z");
        Instant t2 = Instant.parse("2026-01-02T00:00:00Z");
        HksIncomingObservation first = observation(organization, account, "K-1", "URUNLER", t1,
                "UID-1", "PRD-1", "VAR-1", "KG", new BigDecimal("500.000000000000"));
        HksIncomingObservation second = observation(organization, account, "K-1", "URUNLER", t2,
                "UID-1", "PRD-1", "VAR-1", "KG", new BigDecimal("500.000000000000"));
        HksKunye kunye = new HksKunye(organization, account, "K-1", "URUNLER", t1);
        kunye.recordObservation(first);
        kunye.recordObservation(second);
        assertThat(kunye.getDiscoveryObservation()).isSameAs(first);
        assertThat(kunye.getLastObservedAt()).isEqualTo(t2);
        assertThat(kunye.getStatus()).isEqualTo(HksKunyeStatus.DISCOVERED);
        assertThat(kunye.isUniqueIdConflict()).isFalse();
    }

    @Test void conflictingRemoteUniqueIdIsFlaggedAndPreservedAsHistoricalEvidence() {
        Organization organization = organization(UUID.randomUUID());
        HksAccount account = account(organization);
        HksIncomingObservation first = observation(organization, account, "K-1", "URUNLER", Instant.now(),
                "UID-1", null, null, null, null);
        HksIncomingObservation conflicting = observation(organization, account, "K-1", "URUNLER", Instant.now(),
                "UID-2", null, null, null, null);
        HksKunye kunye = new HksKunye(organization, account, "K-1", "URUNLER", Instant.now());
        kunye.recordObservation(first);
        kunye.recordObservation(conflicting);
        assertThat(kunye.isUniqueIdConflict()).isTrue();
        assertThat(kunye.getRemoteUniqueId()).isEqualTo("UID-1");
        assertThat(kunye.getStatus()).isEqualTo(HksKunyeStatus.REQUIRES_REVIEW);
        assertThat(kunye.getReviewReason()).isNotBlank();
        // Manual resolution does not silently erase the fact that a conflict was once observed.
        kunye.verify();
        assertThat(kunye.getStatus()).isEqualTo(HksKunyeStatus.VERIFIED);
        assertThat(kunye.isUniqueIdConflict()).isTrue();
    }

    @Test void conflictingProductVarietyOrUnitFlagsReview() {
        Organization organization = organization(UUID.randomUUID());
        HksAccount account = account(organization);
        HksIncomingObservation first = observation(organization, account, "K-1", "URUNLER", Instant.now(),
                null, "PRD-1", "VAR-1", "KG", null);
        HksIncomingObservation conflicting = observation(organization, account, "K-1", "URUNLER", Instant.now(),
                null, "PRD-2", "VAR-1", "KG", null);
        HksKunye kunye = new HksKunye(organization, account, "K-1", "URUNLER", Instant.now());
        kunye.recordObservation(first);
        kunye.recordObservation(conflicting);
        assertThat(kunye.getProductExternalId()).isEqualTo("PRD-1");
        assertThat(kunye.getStatus()).isEqualTo(HksKunyeStatus.REQUIRES_REVIEW);
    }

    @Test void conflictingRegulatoryQuantityFlagsReviewButScaleDifferencesDoNotFalselyConflict() {
        Organization organization = organization(UUID.randomUUID());
        HksAccount account = account(organization);
        HksIncomingObservation first = observation(organization, account, "K-1", "URUNLER", Instant.now(),
                null, null, null, null, new BigDecimal("500"));
        HksIncomingObservation sameValueDifferentScale = observation(organization, account, "K-1", "URUNLER", Instant.now(),
                null, null, null, null, new BigDecimal("500.000000000000"));
        HksKunye kunye = new HksKunye(organization, account, "K-1", "URUNLER", Instant.now());
        kunye.recordObservation(first);
        kunye.recordObservation(sameValueDifferentScale);
        assertThat(kunye.getStatus()).isEqualTo(HksKunyeStatus.DISCOVERED);
        assertThat(kunye.getInitialQuantity()).isEqualByComparingTo("500");

        HksIncomingObservation conflicting = observation(organization, account, "K-1", "URUNLER", Instant.now(),
                null, null, null, null, new BigDecimal("492"));
        kunye.recordObservation(conflicting);
        assertThat(kunye.getStatus()).isEqualTo(HksKunyeStatus.REQUIRES_REVIEW);
        // The originally declared quantity must never be silently overwritten by later, conflicting evidence.
        assertThat(kunye.getInitialQuantity()).isEqualByComparingTo("500");
    }

    @Test void regulatoryQuantityPreservesFullScaleTwelvePrecision() {
        Organization organization = organization(UUID.randomUUID());
        HksAccount account = account(organization);
        BigDecimal precise = new BigDecimal("123456789012.123456789012");
        HksIncomingObservation withPreciseQuantity = observation(organization, account, "K-1", "URUNLER", Instant.now(),
                null, null, null, null, precise);
        HksKunye kunye = new HksKunye(organization, account, "K-1", "URUNLER", Instant.now());
        kunye.recordObservation(withPreciseQuantity);
        assertThat(kunye.getInitialQuantity()).isEqualByComparingTo(precise);
        assertThat(kunye.getInitialQuantity().scale()).isEqualTo(12);
    }

    @Test void recordNotificationConfirmationRejectsNonConfirmedNotification() {
        Organization organization = organization(UUID.randomUUID());
        HksAccount account = account(organization);
        HksKunye kunye = new HksKunye(organization, account, "K-1", "URUNLER", Instant.now());
        HksNotification pending = notification(organization, account, HksNotificationStatus.SENDING, "K-1", null, null);
        assertThatThrownBy(() -> kunye.recordNotificationConfirmation(pending)).isInstanceOf(IllegalArgumentException.class);
        assertThat(kunye.getSourceNotification()).isNull();
    }

    @Test void recordNotificationConfirmationRejectsMismatchedKunyeNo() {
        Organization organization = organization(UUID.randomUUID());
        HksAccount account = account(organization);
        HksKunye kunye = new HksKunye(organization, account, "K-1", "URUNLER", Instant.now());
        HksNotification confirmed = notification(organization, account, HksNotificationStatus.CONFIRMED, "K-2", null, Instant.now());
        assertThatThrownBy(() -> kunye.recordNotificationConfirmation(confirmed)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test void firstConfirmingNotificationIsPreservedAcrossRepeatedConfirmations() {
        Organization organization = organization(UUID.randomUUID());
        HksAccount account = account(organization);
        Instant t1 = Instant.parse("2026-01-01T00:00:00Z");
        Instant t2 = Instant.parse("2026-01-02T00:00:00Z");
        HksNotification first = notification(organization, account, HksNotificationStatus.CONFIRMED, "K-1", "UID-1", t1);
        HksNotification second = notification(organization, account, HksNotificationStatus.CONFIRMED, "K-1", "UID-1", t2);
        HksKunye kunye = new HksKunye(organization, account, "K-1", "URUNLER", t1);
        kunye.recordNotificationConfirmation(first);
        kunye.recordNotificationConfirmation(second);
        assertThat(kunye.getSourceNotification()).isSameAs(first);
        assertThat(kunye.getLastObservedAt()).isEqualTo(t2);
    }

    @Test void conflictingReturnedUniqueIdOnConfirmationFlagsReview() {
        Organization organization = organization(UUID.randomUUID());
        HksAccount account = account(organization);
        HksNotification first = notification(organization, account, HksNotificationStatus.CONFIRMED, "K-1", "UID-1", Instant.now());
        HksNotification conflicting = notification(organization, account, HksNotificationStatus.CONFIRMED, "K-1", "UID-2", Instant.now());
        HksKunye kunye = new HksKunye(organization, account, "K-1", "URUNLER", Instant.now());
        kunye.recordNotificationConfirmation(first);
        kunye.recordNotificationConfirmation(conflicting);
        assertThat(kunye.isUniqueIdConflict()).isTrue();
        assertThat(kunye.getStatus()).isEqualTo(HksKunyeStatus.REQUIRES_REVIEW);
    }

    @Test void linkReferenceRejectsDirectSelfReference() {
        Organization organization = organization(UUID.randomUUID());
        HksAccount account = account(organization);
        HksKunye kunye = new HksKunye(organization, account, "K-1", "URUNLER", Instant.now());
        ReflectionTestUtils.setField(kunye, "id", UUID.randomUUID());
        assertThatThrownBy(() -> kunye.linkReference(kunye, null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test void linkReferenceFlagsConflictingResolvedReference() {
        Organization organization = organization(UUID.randomUUID());
        HksAccount account = account(organization);
        HksKunye kunye = new HksKunye(organization, account, "K-1", "URUNLER", Instant.now());
        HksKunye referenceA = referenceKunye(organization, account, "K-A");
        HksKunye referenceB = referenceKunye(organization, account, "K-B");
        kunye.linkReference(referenceA, null);
        kunye.linkReference(referenceB, null);
        assertThat(kunye.getReferenceKunye()).isSameAs(referenceA);
        assertThat(kunye.getStatus()).isEqualTo(HksKunyeStatus.REQUIRES_REVIEW);
    }

    @Test void lifecycleTransitionsRejectInvalidSourceStates() {
        Organization organization = organization(UUID.randomUUID());
        HksAccount account = account(organization);
        HksKunye kunye = new HksKunye(organization, account, "K-1", "URUNLER", Instant.now());
        assertThatThrownBy(() -> kunye.activate()).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> kunye.exhaust()).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> kunye.supersede()).isInstanceOf(IllegalStateException.class);

        kunye.verify();
        assertThat(kunye.getStatus()).isEqualTo(HksKunyeStatus.VERIFIED);
        assertThatThrownBy(() -> kunye.exhaust()).isInstanceOf(IllegalStateException.class);

        kunye.activate();
        assertThat(kunye.getStatus()).isEqualTo(HksKunyeStatus.ACTIVE);
        assertThatThrownBy(() -> kunye.activate()).isInstanceOf(IllegalStateException.class);

        kunye.exhaust();
        assertThat(kunye.getStatus()).isEqualTo(HksKunyeStatus.EXHAUSTED);
        assertThatThrownBy(() -> kunye.verify()).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> kunye.supersede()).isInstanceOf(IllegalStateException.class);
    }

    @Test void verifyDoesNotClaimLiveHksVerificationOccurred() {
        // verify() is a local operator action only; it must never itself contact HKS or infer remote truth.
        Organization organization = organization(UUID.randomUUID());
        HksAccount account = account(organization);
        HksKunye kunye = new HksKunye(organization, account, "K-1", "URUNLER", Instant.now());
        assertThat(kunye.getStatus()).isEqualTo(HksKunyeStatus.DISCOVERED);
        kunye.verify();
        assertThat(kunye.getStatus()).isEqualTo(HksKunyeStatus.VERIFIED);
        assertThat(kunye.getDiscoveryObservation()).isNull();
        assertThat(kunye.getSourceNotification()).isNull();
    }

    private static Organization organization(UUID id) {
        Organization value = mock(Organization.class); when(value.getId()).thenReturn(id); return value;
    }

    private static HksAccount account(Organization organization) {
        HksAccount value = mock(HksAccount.class);
        when(value.getId()).thenReturn(UUID.randomUUID());
        when(value.getOrganization()).thenReturn(organization);
        return value;
    }

    private static HksKunye referenceKunye(Organization organization, HksAccount account, String externalKunyeNo) {
        HksKunye value = new HksKunye(organization, account, externalKunyeNo, "URUNLER", Instant.now());
        ReflectionTestUtils.setField(value, "id", UUID.randomUUID());
        return value;
    }

    private static HksIncomingObservation observation(Organization organization, HksAccount account, String externalKunyeNo,
            String sourceOperation, Instant observedAt, String remoteUniqueId, String productExternalId,
            String varietyExternalId, String quantityUnitExternalId, BigDecimal declaredQuantity) {
        HksIncomingObservation value = mock(HksIncomingObservation.class);
        when(value.getOrganization()).thenReturn(organization);
        when(value.getAccount()).thenReturn(account);
        when(value.getExternalKunyeNo()).thenReturn(externalKunyeNo);
        when(value.getSourceOperation()).thenReturn(sourceOperation);
        when(value.getObservedAt()).thenReturn(observedAt);
        when(value.getRemoteUniqueId()).thenReturn(remoteUniqueId);
        when(value.getProductExternalId()).thenReturn(productExternalId);
        when(value.getVarietyExternalId()).thenReturn(varietyExternalId);
        when(value.getQuantityUnitExternalId()).thenReturn(quantityUnitExternalId);
        when(value.getDeclaredQuantity()).thenReturn(declaredQuantity);
        when(value.getId()).thenReturn(UUID.randomUUID());
        return value;
    }

    private static HksNotification notification(Organization organization, HksAccount account, HksNotificationStatus status,
            String returnedKunyeNo, String returnedUniqueId, Instant confirmedAt) {
        HksNotification value = mock(HksNotification.class);
        when(value.getOrganization()).thenReturn(organization);
        when(value.getAccount()).thenReturn(account);
        when(value.getStatus()).thenReturn(status);
        when(value.getReturnedKunyeNo()).thenReturn(returnedKunyeNo);
        when(value.getReturnedUniqueId()).thenReturn(returnedUniqueId);
        when(value.getConfirmedAt()).thenReturn(confirmedAt);
        when(value.getId()).thenReturn(UUID.randomUUID());
        return value;
    }
}
