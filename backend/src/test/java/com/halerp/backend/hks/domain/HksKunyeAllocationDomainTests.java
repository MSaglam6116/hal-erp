package com.halerp.backend.hks.domain;

import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.sale.domain.Sale;
import com.halerp.backend.sale.domain.SaleItem;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.user.domain.AppUser;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Phase 5C domain-level invariants for HksKunyeAllocation identity and lifecycle. */
class HksKunyeAllocationDomainTests {

    @Test void constructorRejectsAccountFromAnotherOrganization() {
        Organization organization = organization(UUID.randomUUID());
        HksAccount account = account(organization(UUID.randomUUID()));
        HksKunye kunye = kunye(organization, account);
        SaleItem saleItem = saleItem(organization, UnitOfMeasure.KG);
        AppUser actor = mock(AppUser.class);
        assertThatThrownBy(() -> new HksKunyeAllocation(organization, account, saleItem, kunye,
                new BigDecimal("10.000"), UnitOfMeasure.KG, actor))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void constructorRejectsKunyeFromAnotherAccount() {
        Organization organization = organization(UUID.randomUUID());
        HksAccount account = account(organization);
        HksAccount otherAccount = account(organization);
        HksKunye kunye = kunye(organization, otherAccount);
        SaleItem saleItem = saleItem(organization, UnitOfMeasure.KG);
        AppUser actor = mock(AppUser.class);
        assertThatThrownBy(() -> new HksKunyeAllocation(organization, account, saleItem, kunye,
                new BigDecimal("10.000"), UnitOfMeasure.KG, actor))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void constructorRejectsSaleItemFromAnotherOrganization() {
        Organization organization = organization(UUID.randomUUID());
        HksAccount account = account(organization);
        HksKunye kunye = kunye(organization, account);
        SaleItem saleItem = saleItem(organization(UUID.randomUUID()), UnitOfMeasure.KG);
        AppUser actor = mock(AppUser.class);
        assertThatThrownBy(() -> new HksKunyeAllocation(organization, account, saleItem, kunye,
                new BigDecimal("10.000"), UnitOfMeasure.KG, actor))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void constructorRejectsNonPositiveQuantityAndNullUnit() {
        Organization organization = organization(UUID.randomUUID());
        HksAccount account = account(organization);
        HksKunye kunye = kunye(organization, account);
        SaleItem saleItem = saleItem(organization, UnitOfMeasure.KG);
        AppUser actor = mock(AppUser.class);
        assertThatThrownBy(() -> new HksKunyeAllocation(organization, account, saleItem, kunye,
                BigDecimal.ZERO, UnitOfMeasure.KG, actor)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new HksKunyeAllocation(organization, account, saleItem, kunye,
                new BigDecimal("10.000"), null, actor)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test void confirmRequiresReservedAndSetsConfirmedAt() {
        HksKunyeAllocation allocation = reservedAllocation();
        assertThat(allocation.getConfirmedAt()).isNull();
        allocation.confirm(Instant.now());
        assertThat(allocation.getStatus()).isEqualTo(HksKunyeAllocationStatus.CONFIRMED);
        assertThat(allocation.getConfirmedAt()).isNotNull();
        assertThatThrownBy(() -> allocation.confirm(Instant.now())).isInstanceOf(IllegalStateException.class);
    }

    @Test void releaseIsIdempotentButRejectsAConfirmedAllocation() {
        HksKunyeAllocation allocation = reservedAllocation();
        AppUser actor = mock(AppUser.class);
        allocation.release(actor, "No longer needed", Instant.now());
        assertThat(allocation.getStatus()).isEqualTo(HksKunyeAllocationStatus.RELEASED);
        // Idempotent: calling release again on an already-released allocation is a silent no-op.
        allocation.release(actor, "again", Instant.now());
        assertThat(allocation.getStatus()).isEqualTo(HksKunyeAllocationStatus.RELEASED);

        HksKunyeAllocation confirmed = reservedAllocation();
        confirmed.confirm(Instant.now());
        assertThatThrownBy(() -> confirmed.release(actor, "wrong path", Instant.now()))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test void releaseValidatesReasonBeforeMutatingState() {
        // Regression for the release()/supersedeWithCorrection() ordering bug found in
        // HksLotAssociation: a rejected call must never leave the object mutated.
        HksKunyeAllocation allocation = reservedAllocation();
        AppUser actor = mock(AppUser.class);
        assertThatThrownBy(() -> allocation.release(actor, " ", Instant.now())).isInstanceOf(IllegalArgumentException.class);
        assertThat(allocation.getStatus()).isEqualTo(HksKunyeAllocationStatus.RESERVED);
        allocation.release(actor, "Now releasing for real", Instant.now());
        assertThat(allocation.getStatus()).isEqualTo(HksKunyeAllocationStatus.RELEASED);
    }

    @Test void reverseIsIdempotentAndOnlyAppliesToConfirmedAllocationsAndPreservesConfirmedAt() {
        HksKunyeAllocation allocation = reservedAllocation();
        AppUser actor = mock(AppUser.class);
        assertThatThrownBy(() -> allocation.reverse(actor, "too early", Instant.now())).isInstanceOf(IllegalStateException.class);

        allocation.confirm(Instant.now());
        Instant confirmedAt = allocation.getConfirmedAt();
        allocation.reverse(actor, "Sale was cancelled", Instant.now());
        assertThat(allocation.getStatus()).isEqualTo(HksKunyeAllocationStatus.REVERSED);
        // The historical fact that this allocation was once confirmed is preserved, not erased.
        assertThat(allocation.getConfirmedAt()).isEqualTo(confirmedAt);
        // Idempotent: reversing an already-reversed allocation is a silent no-op.
        allocation.reverse(actor, "again", Instant.now());
        assertThat(allocation.getStatus()).isEqualTo(HksKunyeAllocationStatus.REVERSED);
    }

    @Test void flagForReviewAndResolveReviewRoundTrip() {
        HksKunyeAllocation allocation = reservedAllocation();
        allocation.flagForReview("Suspected duplicate evidence");
        assertThat(allocation.getStatus()).isEqualTo(HksKunyeAllocationStatus.REQUIRES_REVIEW);
        assertThat(allocation.getReviewReason()).isEqualTo("Suspected duplicate evidence");
        allocation.resolveReview();
        assertThat(allocation.getStatus()).isEqualTo(HksKunyeAllocationStatus.RESERVED);
        assertThatThrownBy(allocation::resolveReview).isInstanceOf(IllegalStateException.class);
    }

    private static HksKunyeAllocation reservedAllocation() {
        Organization organization = organization(UUID.randomUUID());
        HksAccount account = account(organization);
        HksKunye kunye = kunye(organization, account);
        SaleItem saleItem = saleItem(organization, UnitOfMeasure.KG);
        AppUser actor = mock(AppUser.class);
        return new HksKunyeAllocation(organization, account, saleItem, kunye, new BigDecimal("10.000"), UnitOfMeasure.KG, actor);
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

    private static HksKunye kunye(Organization organization, HksAccount account) {
        HksKunye value = mock(HksKunye.class);
        when(value.getId()).thenReturn(UUID.randomUUID());
        when(value.getOrganization()).thenReturn(organization);
        when(value.getAccount()).thenReturn(account);
        return value;
    }

    private static SaleItem saleItem(Organization organization, UnitOfMeasure unit) {
        Sale sale = mock(Sale.class);
        when(sale.getOrganization()).thenReturn(organization);
        SaleItem value = mock(SaleItem.class);
        when(value.getId()).thenReturn(UUID.randomUUID());
        when(value.getSale()).thenReturn(sale);
        when(value.getUnit()).thenReturn(unit);
        return value;
    }
}
