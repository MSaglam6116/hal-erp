package com.halerp.backend.hks.application;

import com.halerp.backend.hks.domain.*;
import com.halerp.backend.hks.integration.soap.HksWriteProperties;
import com.halerp.backend.hks.persistence.*;
import com.halerp.backend.organization.domain.Branch;
import com.halerp.backend.organization.domain.Company;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.sale.persistence.SaleRepository;
import com.halerp.backend.sale.domain.Sale;
import com.halerp.backend.sale.domain.SaleItem;
import com.halerp.backend.sale.domain.SaleStatus;
import com.halerp.backend.user.domain.AppUser;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Phase 5D safety review: the official outbound HKS sales contract is unverified, so
 * SALE_KUNYE_ALLOCATION notifications must never actually dispatch - regardless of the general
 * {@code dispatchEnabled} switch already used by the established incoming-goods source types -
 * until {@code saleDispatchEnabled} is explicitly turned on, and even then must be re-verified
 * against the live allocation state (not the state at creation time) at every dispatch attempt.
 */
class HksDispatchTransactionsSaleGuardTests {
    private final HksNotificationRepository notifications = mock(HksNotificationRepository.class);
    private final HksSubmissionAttemptRepository attempts = mock(HksSubmissionAttemptRepository.class);
    private final HksNotificationStatusHistoryRepository history = mock(HksNotificationStatusHistoryRepository.class);
    private final HksKunyeAllocationRepository kunyeAllocations = mock(HksKunyeAllocationRepository.class);
    private final HksKunyeAllocationLotBindingRepository kunyeAllocationBindings = mock(HksKunyeAllocationLotBindingRepository.class);
    private final HksRusumCalculationService rusumCalculation = mock(HksRusumCalculationService.class);
    private final HksWriteProperties properties = new HksWriteProperties();
    private final SaleRepository sales = mock(SaleRepository.class);
    private final HksDispatchTransactions transactions = new HksDispatchTransactions(notifications, attempts,
            history, kunyeAllocations, kunyeAllocationBindings, rusumCalculation, properties, sales);

    private final Organization organization = mock(Organization.class);
    private final HksAccount account = mock(HksAccount.class);
    private final Branch branch = mock(Branch.class);
    private final AppUser actor = mock(AppUser.class);
    private final UUID organizationId = UUID.randomUUID();
    private final UUID accountId = UUID.randomUUID();

    {
        when(organization.getId()).thenReturn(organizationId);
        when(account.getId()).thenReturn(accountId);
        when(account.getOrganization()).thenReturn(organization);
        when(account.isEnabled()).thenReturn(true);
        when(account.getAccountMode()).thenReturn(HksAccountMode.READ_WRITE);
        Company company = mock(Company.class);
        when(company.getOrganization()).thenReturn(organization);
        when(branch.getCompany()).thenReturn(company);
    }

    @Test void claimEligibleSkipsSaleNotificationsWhileSaleDispatchIsDisabledButStillClaimsOtherSourceTypes() {
        properties.setDispatchEnabled(true);
        // saleDispatchEnabled defaults to false: fail-closed.
        HksNotification saleNotification = readyNotification(HksNotificationSourceType.SALE_KUNYE_ALLOCATION, UUID.randomUUID());
        HksNotification otherNotification = readyNotification(HksNotificationSourceType.GOODS_RECEIPT, UUID.randomUUID());
        when(notifications.claimCandidatesForEnabledSources(any(), anyInt(), eq(false)))
                .thenReturn(List.of(saleNotification, otherNotification));

        List<HksDispatchTransactions.Claim> claims = transactions.claimEligible();

        assertThat(claims).hasSize(1);
        assertThat(claims.getFirst().notificationId()).isEqualTo(otherNotification.getId());
        assertThat(saleNotification.getStatus()).isEqualTo(HksNotificationStatus.READY);
        assertThat(otherNotification.getStatus()).isEqualTo(HksNotificationStatus.SENDING);
        verify(attempts, times(1)).save(any());
    }

    @Test void claimEligibleClaimsSaleNotificationsOnceSaleDispatchIsExplicitlyEnabled() {
        properties.setDispatchEnabled(true);
        properties.setSaleDispatchEnabled(true);
        HksNotification saleNotification = readyNotification(HksNotificationSourceType.SALE_KUNYE_ALLOCATION, UUID.randomUUID());
        when(notifications.claimCandidatesForEnabledSources(any(), anyInt(), eq(true)))
                .thenReturn(List.of(saleNotification));

        List<HksDispatchTransactions.Claim> claims = transactions.claimEligible();

        assertThat(claims).hasSize(1);
        assertThat(saleNotification.getStatus()).isEqualTo(HksNotificationStatus.SENDING);
    }

    @Test void markDispatchStartedDefersASaleNotificationIfSaleDispatchWasDisabledAfterClaim() {
        properties.setDispatchEnabled(true);
        HksNotification notification = readyNotification(HksNotificationSourceType.SALE_KUNYE_ALLOCATION, UUID.randomUUID());
        HksDispatchTransactions.Claim claim = claimDirectly(notification);
        // saleDispatchEnabled left false, simulating the flag flipping off between claim and dispatch-start.
        HksSubmissionAttempt attempt = mock(HksSubmissionAttempt.class);
        when(attempt.getCompletedAt()).thenReturn(null);
        when(notifications.findForUpdate(claim.notificationId(), organizationId)).thenReturn(Optional.of(notification));
        when(attempts.findForUpdate(claim.notificationId(), claim.attemptNumber(), organizationId)).thenReturn(Optional.of(attempt));

        boolean started = transactions.markDispatchStarted(claim);

        assertThat(started).isFalse();
        assertThat(notification.getStatus()).isEqualTo(HksNotificationStatus.RETRY_WAIT);
        assertThat(notification.getLastErrorCategory()).isEqualTo("SALE_DISPATCH_DISABLED");
        verify(attempt, never()).markDispatchStarted(any());
    }

    @Test void prepareRoutesToReviewWhenTheSaleAllocationIsNoLongerConfirmed() {
        HksNotification notification = readyNotification(HksNotificationSourceType.SALE_KUNYE_ALLOCATION, UUID.randomUUID());
        HksDispatchTransactions.Claim claim = claimDirectly(notification);
        HksSubmissionAttempt attempt = mock(HksSubmissionAttempt.class);
        when(notifications.findForUpdate(claim.notificationId(), organizationId)).thenReturn(Optional.of(notification));
        when(attempts.findForUpdate(claim.notificationId(), claim.attemptNumber(), organizationId)).thenReturn(Optional.of(attempt));

        HksKunyeAllocation allocation = mock(HksKunyeAllocation.class);
        when(allocation.getId()).thenReturn(UUID.randomUUID());
        when(allocation.getAccount()).thenReturn(account);
        when(allocation.getStatus()).thenReturn(HksKunyeAllocationStatus.REVERSED);
        when(kunyeAllocations.findForUpdate(notification.getSourceId(), organizationId))
                .thenReturn(Optional.of(allocation));

        HksDispatchTransactions.DispatchSnapshot snapshot = transactions.prepare(claim);

        assertThat(snapshot).isNull();
        assertThat(notification.getStatus()).isEqualTo(HksNotificationStatus.REQUIRES_REVIEW);
        verifyNoInteractions(kunyeAllocationBindings);
    }

    @Test void prepareRoutesToReviewWhenTheSaleAllocationsFullBoundQuantityIsNoLongerCovered() {
        HksNotification notification = readyNotification(HksNotificationSourceType.SALE_KUNYE_ALLOCATION, UUID.randomUUID());
        HksDispatchTransactions.Claim claim = claimDirectly(notification);
        HksSubmissionAttempt attempt = mock(HksSubmissionAttempt.class);
        when(notifications.findForUpdate(claim.notificationId(), organizationId)).thenReturn(Optional.of(notification));
        when(attempts.findForUpdate(claim.notificationId(), claim.attemptNumber(), organizationId)).thenReturn(Optional.of(attempt));

        HksKunyeAllocation allocation = mock(HksKunyeAllocation.class);
        UUID allocationId = UUID.randomUUID();
        when(allocation.getId()).thenReturn(allocationId);
        when(allocation.getAccount()).thenReturn(account);
        when(allocation.getStatus()).thenReturn(HksKunyeAllocationStatus.CONFIRMED);
        when(allocation.getAllocatedQuantity()).thenReturn(new BigDecimal("10.000"));
        stubCompletedSale(allocation);
        when(kunyeAllocations.findForUpdate(notification.getSourceId(), organizationId))
                .thenReturn(Optional.of(allocation));
        when(kunyeAllocationBindings.sumBoundQuantityForAllocation(organizationId, allocationId))
                .thenReturn(new BigDecimal("4.000"));

        HksDispatchTransactions.DispatchSnapshot snapshot = transactions.prepare(claim);

        assertThat(snapshot).isNull();
        assertThat(notification.getStatus()).isEqualTo(HksNotificationStatus.REQUIRES_REVIEW);
    }

    @Test void prepareRoutesToReviewWhenTheAuthoritativeSaleWasCancelledAfterQueueing() {
        HksNotification notification = readyNotification(HksNotificationSourceType.SALE_KUNYE_ALLOCATION,
                UUID.randomUUID());
        HksDispatchTransactions.Claim claim = claimDirectly(notification);
        HksSubmissionAttempt attempt = mock(HksSubmissionAttempt.class);
        when(notifications.findForUpdate(claim.notificationId(), organizationId)).thenReturn(Optional.of(notification));
        when(attempts.findForUpdate(claim.notificationId(), claim.attemptNumber(), organizationId))
                .thenReturn(Optional.of(attempt));
        HksKunyeAllocation allocation = mock(HksKunyeAllocation.class);
        when(allocation.getId()).thenReturn(UUID.randomUUID());
        when(allocation.getAccount()).thenReturn(account);
        when(allocation.getStatus()).thenReturn(HksKunyeAllocationStatus.CONFIRMED);
        when(kunyeAllocations.findForUpdate(notification.getSourceId(), organizationId))
                .thenReturn(Optional.of(allocation));
        stubCompletedSale(allocation);
        when(allocation.getSaleItem().getSale().getStatus()).thenReturn(SaleStatus.CANCELLED);

        assertThat(transactions.prepare(claim)).isNull();

        assertThat(notification.getStatus()).isEqualTo(HksNotificationStatus.REQUIRES_REVIEW);
        verifyNoInteractions(kunyeAllocationBindings);
    }

    @Test void markDispatchStartedRoutesToReviewWhenTheAllocationWasReversedAfterPrepareSucceeded() {
        // The actual race this round closes: prepare() ran earlier (in a separate, already-committed
        // transaction) and saw a CONFIRMED, fully-bound allocation, but the sale was cancelled -
        // HksKunyeAllocationService.reverse() - in the window before markDispatchStarted() (the last
        // transactional boundary before the un-transacted network call) ever ran. Without a re-check
        // HERE, this notification would sail through to the real SOAP call for a cancelled sale.
        properties.setDispatchEnabled(true);
        // Must also be past the sale-dispatch kill switch, otherwise markDispatchStarted() correctly
        // (and fail-closed-ly) exits at the SALE_DISPATCH_DISABLED check before ever reaching
        // saleSourceNoLongerEligible() - which is exactly the path this test needs to exercise.
        properties.setSaleDispatchEnabled(true);
        HksNotification notification = readyNotification(HksNotificationSourceType.SALE_KUNYE_ALLOCATION, UUID.randomUUID());
        HksDispatchTransactions.Claim claim = claimDirectly(notification);
        HksSubmissionAttempt attempt = mock(HksSubmissionAttempt.class);
        when(attempt.getCompletedAt()).thenReturn(null);
        when(notifications.findForUpdate(claim.notificationId(), organizationId)).thenReturn(Optional.of(notification));
        when(attempts.findForUpdate(claim.notificationId(), claim.attemptNumber(), organizationId)).thenReturn(Optional.of(attempt));

        HksKunyeAllocation allocation = mock(HksKunyeAllocation.class);
        when(allocation.getId()).thenReturn(UUID.randomUUID());
        when(allocation.getAccount()).thenReturn(account);
        // By the time markDispatchStarted() (re-)locks and reads it, the allocation has since been
        // reversed - simulating a reverse() commit that landed strictly between prepare() and here.
        when(allocation.getStatus()).thenReturn(HksKunyeAllocationStatus.REVERSED);
        when(kunyeAllocations.findForUpdate(notification.getSourceId(), organizationId))
                .thenReturn(Optional.of(allocation));

        boolean started = transactions.markDispatchStarted(claim);

        assertThat(started).isFalse();
        assertThat(notification.getStatus()).isEqualTo(HksNotificationStatus.REQUIRES_REVIEW);
        assertThat(notification.getLastErrorCategory()).isEqualTo("SALE_SOURCE_NO_LONGER_ELIGIBLE");
        verify(attempt, never()).markDispatchStarted(any());
    }

    @Test void prepareSucceedsForAStillFullyEligibleSaleNotification() {
        HksNotification notification = readyNotification(HksNotificationSourceType.SALE_KUNYE_ALLOCATION, UUID.randomUUID());
        HksDispatchTransactions.Claim claim = claimDirectly(notification);
        HksSubmissionAttempt attempt = mock(HksSubmissionAttempt.class);
        when(notifications.findForUpdate(claim.notificationId(), organizationId)).thenReturn(Optional.of(notification));
        when(attempts.findForUpdate(claim.notificationId(), claim.attemptNumber(), organizationId)).thenReturn(Optional.of(attempt));

        HksKunyeAllocation allocation = mock(HksKunyeAllocation.class);
        UUID allocationId = UUID.randomUUID();
        when(allocation.getId()).thenReturn(allocationId);
        when(allocation.getAccount()).thenReturn(account);
        when(allocation.getStatus()).thenReturn(HksKunyeAllocationStatus.CONFIRMED);
        when(allocation.getAllocatedQuantity()).thenReturn(new BigDecimal("10.000"));
        stubCompletedSale(allocation);
        when(kunyeAllocations.findForUpdate(notification.getSourceId(), organizationId))
                .thenReturn(Optional.of(allocation));
        when(kunyeAllocationBindings.sumBoundQuantityForAllocation(organizationId, allocationId))
                .thenReturn(new BigDecimal("10.000"));

        HksDispatchTransactions.DispatchSnapshot snapshot = transactions.prepare(claim);

        assertThat(snapshot).isNotNull();
        assertThat(notification.getStatus()).isEqualTo(HksNotificationStatus.SENDING);
    }

    /** A READY notification (approved but never claimed) for the given source. */
    private HksNotification readyNotification(HksNotificationSourceType sourceType, UUID sourceId) {
        HksNotification notification = new HksNotification(organization, account, branch, sourceType, sourceId, 1,
                hex64("k" + UUID.randomUUID()), hex64("p" + UUID.randomUUID()), hex64("m" + UUID.randomUUID()), (short) 1,
                new EncryptedHksSubmissionPayload(new byte[20], new byte[12], (short) 1, 1),
                null, null, null, actor);
        ReflectionTestUtils.setField(notification, "id", UUID.randomUUID());
        notification.approve(actor, Instant.now());
        return notification;
    }

    /** A syntactically valid 64-hex-char stand-in hash; content never needs to be a real SHA-256 digest here. */
    private static String hex64(String seed) {
        String base = Integer.toHexString(Math.abs(seed.hashCode()));
        StringBuilder builder = new StringBuilder();
        while (builder.length() < 64) builder.append(base);
        return builder.substring(0, 64);
    }

    /** Directly transitions a notification to SENDING and returns the matching Claim, bypassing claimEligible(). */
    private HksDispatchTransactions.Claim claimDirectly(HksNotification notification) {
        UUID token = UUID.randomUUID();
        notification.claim("test-worker", token, Instant.now(), java.time.Duration.ofMinutes(5));
        return new HksDispatchTransactions.Claim(organizationId, accountId, notification.getId(),
                notification.getAttemptCount(), token, "test-worker");
    }

    private void stubCompletedSale(HksKunyeAllocation allocation) {
        SaleItem item = mock(SaleItem.class);
        Sale sale = mock(Sale.class);
        UUID saleId = UUID.randomUUID();
        when(allocation.getSaleItem()).thenReturn(item);
        when(item.getSale()).thenReturn(sale);
        when(sale.getId()).thenReturn(saleId);
        when(sale.getOrganization()).thenReturn(organization);
        when(sale.getStatus()).thenReturn(SaleStatus.COMPLETED);
        when(sales.findByIdForUpdate(saleId)).thenReturn(Optional.of(sale));
    }
}
