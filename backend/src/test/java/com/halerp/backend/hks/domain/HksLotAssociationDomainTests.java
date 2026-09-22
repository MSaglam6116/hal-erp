package com.halerp.backend.hks.domain;

import com.halerp.backend.inventory.domain.Lot;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.user.domain.AppUser;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Phase 5B domain-level invariants for HksLotAssociation identity, quantity and correction lifecycle. */
class HksLotAssociationDomainTests {

    @Test void constructorRejectsAccountFromAnotherOrganization() {
        Organization organization = organization(UUID.randomUUID());
        HksAccount account = account(organization(UUID.randomUUID()));
        HksKunye kunye = kunye(organization, account, "K-1");
        Lot lot = lot(organization);
        AppUser actor = mock(AppUser.class);
        assertThatThrownBy(() -> new HksLotAssociation(organization, account, kunye, lot,
                new BigDecimal("10.000"), UnitOfMeasure.KG, null, actor))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void constructorRejectsKunyeFromAnotherAccount() {
        Organization organization = organization(UUID.randomUUID());
        HksAccount account = account(organization);
        HksAccount otherAccount = account(organization);
        HksKunye kunye = kunye(organization, otherAccount, "K-1");
        Lot lot = lot(organization);
        AppUser actor = mock(AppUser.class);
        assertThatThrownBy(() -> new HksLotAssociation(organization, account, kunye, lot,
                new BigDecimal("10.000"), UnitOfMeasure.KG, null, actor))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void constructorRejectsLotFromAnotherOrganization() {
        Organization organization = organization(UUID.randomUUID());
        HksAccount account = account(organization);
        HksKunye kunye = kunye(organization, account, "K-1");
        Lot lot = lot(organization(UUID.randomUUID()));
        AppUser actor = mock(AppUser.class);
        assertThatThrownBy(() -> new HksLotAssociation(organization, account, kunye, lot,
                new BigDecimal("10.000"), UnitOfMeasure.KG, null, actor))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void constructorRejectsNonPositiveQuantity() {
        Organization organization = organization(UUID.randomUUID());
        HksAccount account = account(organization);
        HksKunye kunye = kunye(organization, account, "K-1");
        Lot lot = lot(organization);
        AppUser actor = mock(AppUser.class);
        assertThatThrownBy(() -> new HksLotAssociation(organization, account, kunye, lot,
                BigDecimal.ZERO, UnitOfMeasure.KG, null, actor))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new HksLotAssociation(organization, account, kunye, lot,
                new BigDecimal("-1"), UnitOfMeasure.KG, null, actor))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void constructorRejectsNullUnit() {
        Organization organization = organization(UUID.randomUUID());
        HksAccount account = account(organization);
        HksKunye kunye = kunye(organization, account, "K-1");
        Lot lot = lot(organization);
        AppUser actor = mock(AppUser.class);
        assertThatThrownBy(() -> new HksLotAssociation(organization, account, kunye, lot,
                new BigDecimal("10.000"), null, null, actor))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void constructorRejectsCorrectionReferencingADifferentKunyeOrLot() {
        Organization organization = organization(UUID.randomUUID());
        HksAccount account = account(organization);
        HksKunye kunye = kunye(organization, account, "K-1");
        HksKunye otherKunye = kunye(organization, account, "K-2");
        Lot lot = lot(organization);
        AppUser actor = mock(AppUser.class);
        HksLotAssociation original = new HksLotAssociation(organization, account, kunye, lot,
                new BigDecimal("10.000"), UnitOfMeasure.KG, null, actor);
        assertThatThrownBy(() -> new HksLotAssociation(organization, account, otherKunye, lot,
                new BigDecimal("5.000"), UnitOfMeasure.KG, original, actor))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void releaseRequiresActiveStatusAndReason() {
        Organization organization = organization(UUID.randomUUID());
        HksAccount account = account(organization);
        HksKunye kunye = kunye(organization, account, "K-1");
        Lot lot = lot(organization);
        AppUser actor = mock(AppUser.class);
        HksLotAssociation association = new HksLotAssociation(organization, account, kunye, lot,
                new BigDecimal("10.000"), UnitOfMeasure.KG, null, actor);
        assertThatThrownBy(() -> association.release(actor, " ", Instant.now())).isInstanceOf(IllegalArgumentException.class);
        association.release(actor, "No longer covers this künye", Instant.now());
        assertThat(association.getStatus()).isEqualTo(HksLotAssociationStatus.RELEASED);
        assertThat(association.getReleaseReason()).isEqualTo("No longer covers this künye");
        assertThat(association.getReleasedAt()).isNotNull();
        assertThatThrownBy(() -> association.release(actor, "again", Instant.now())).isInstanceOf(IllegalStateException.class);
    }

    @Test void correctionChainPreservesTheSupersededRowAsHistory() {
        Organization organization = organization(UUID.randomUUID());
        HksAccount account = account(organization);
        HksKunye kunye = kunye(organization, account, "K-1");
        Lot lot = lot(organization);
        AppUser actor = mock(AppUser.class);
        HksLotAssociation original = new HksLotAssociation(organization, account, kunye, lot,
                new BigDecimal("10.000"), UnitOfMeasure.KG, null, actor);
        original.supersedeWithCorrection(actor, "Measured quantity was wrong", Instant.now());
        assertThat(original.getStatus()).isEqualTo(HksLotAssociationStatus.CORRECTED);
        assertThat(original.getAssociatedQuantity()).isEqualByComparingTo("10.000");

        HksLotAssociation corrected = new HksLotAssociation(organization, account, kunye, lot,
                new BigDecimal("8.000"), UnitOfMeasure.KG, original, actor);
        assertThat(corrected.getCorrects()).isSameAs(original);
        assertThat(corrected.getStatus()).isEqualTo(HksLotAssociationStatus.ACTIVE);
        assertThatThrownBy(() -> original.supersedeWithCorrection(actor, "again", Instant.now()))
                .isInstanceOf(IllegalStateException.class);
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

    private static HksKunye kunye(Organization organization, HksAccount account, String externalKunyeNo) {
        // Mocked (not constructed) so getId() is always stable and non-null - a real HksKunye built
        // via its constructor only gets an id once persisted, which would NPE the corrects-chain
        // check below (the same class of bug fixed earlier in HksKunyeDomainTests).
        HksKunye value = mock(HksKunye.class);
        when(value.getId()).thenReturn(UUID.randomUUID());
        when(value.getOrganization()).thenReturn(organization);
        when(value.getAccount()).thenReturn(account);
        when(value.getExternalKunyeNo()).thenReturn(externalKunyeNo);
        return value;
    }

    private static Lot lot(Organization organization) {
        Lot value = mock(Lot.class);
        when(value.getId()).thenReturn(UUID.randomUUID());
        when(value.getOrganization()).thenReturn(organization);
        return value;
    }
}
