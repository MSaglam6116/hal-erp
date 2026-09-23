package com.halerp.backend.hks.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.AuditAction;
import com.halerp.backend.hks.api.dto.*;
import com.halerp.backend.hks.domain.*;
import com.halerp.backend.hks.persistence.*;
import com.halerp.backend.inventory.domain.Lot;
import com.halerp.backend.inventory.persistence.LotRepository;
import com.halerp.backend.organization.domain.Branch;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Phase 5B service-layer tenant/branch enforcement, unit/quantity validation and correction lifecycle. */
class HksLotAssociationServiceTests {

    @Test void createBuildsAssociationAndAuditsLotAndKunyeProvenance() {
        Fixture fixture = new Fixture();
        HksKunye kunye = fixture.kunye();
        Lot lot = fixture.lot(new BigDecimal("100.000"), UnitOfMeasure.KG);
        fixture.stubKunyeLookup(kunye);
        fixture.stubLotLookup(lot);
        fixture.stubWorkplaceCoverage(true);
        when(fixture.repository.existsByOrganizationIdAndAccountIdAndKunyeIdAndLotIdAndStatus(
                fixture.organizationId, fixture.accountId, kunye.getId(), lot.getId(), HksLotAssociationStatus.ACTIVE))
                .thenReturn(false);
        when(fixture.repository.sumActiveQuantityForLot(fixture.organizationId, lot.getId(), null))
                .thenReturn(BigDecimal.ZERO);
        when(fixture.repository.saveAndFlush(any())).thenAnswer(fixture::persist);

        HksLotAssociationResponse response = fixture.service.create(fixture.accountId,
                new CreateHksLotAssociationRequest(kunye.getId(), lot.getId(), new BigDecimal("40.000"), UnitOfMeasure.KG));

        assertThat(response.status()).isEqualTo(HksLotAssociationStatus.ACTIVE);
        assertThat(response.associatedQuantity()).isEqualByComparingTo("40.000");
        ArgumentCaptor<Map> metadata = ArgumentCaptor.forClass(Map.class);
        verify(fixture.auditService).record(eq(fixture.organizationId), eq(fixture.branchId), any(), any(),
                eq(AuditAction.CREATE), metadata.capture());
        assertThat(metadata.getValue()).containsEntry("lotId", lot.getId()).containsEntry("kunyeId", kunye.getId());
    }

    @Test void createRejectsWhenNoActiveWorkplaceMappingCoversTheLotsBranch() {
        Fixture fixture = new Fixture();
        HksKunye kunye = fixture.kunye();
        Lot lot = fixture.lot(new BigDecimal("100.000"), UnitOfMeasure.KG);
        fixture.stubKunyeLookup(kunye);
        fixture.stubLotLookup(lot);
        fixture.stubWorkplaceCoverage(false);

        assertThatThrownBy(() -> fixture.service.create(fixture.accountId,
                new CreateHksLotAssociationRequest(kunye.getId(), lot.getId(), new BigDecimal("10.000"), UnitOfMeasure.KG)))
                .isInstanceOf(HksInvalidRequestException.class);
        verify(fixture.repository, never()).saveAndFlush(any());
    }

    @Test void createRejectsUnitMismatchRatherThanAssumingEquivalence() {
        Fixture fixture = new Fixture();
        HksKunye kunye = fixture.kunye();
        Lot lot = fixture.lot(new BigDecimal("100.000"), UnitOfMeasure.KG);
        fixture.stubKunyeLookup(kunye);
        fixture.stubLotLookup(lot);
        fixture.stubWorkplaceCoverage(true);

        assertThatThrownBy(() -> fixture.service.create(fixture.accountId,
                new CreateHksLotAssociationRequest(kunye.getId(), lot.getId(), new BigDecimal("10.000"), UnitOfMeasure.PIECE)))
                .isInstanceOf(HksInvalidRequestException.class);
        verify(fixture.repository, never()).saveAndFlush(any());
    }

    @Test void createRejectsDuplicateActiveAssociationForSameKunyeAndLot() {
        Fixture fixture = new Fixture();
        HksKunye kunye = fixture.kunye();
        Lot lot = fixture.lot(new BigDecimal("100.000"), UnitOfMeasure.KG);
        fixture.stubKunyeLookup(kunye);
        fixture.stubLotLookup(lot);
        fixture.stubWorkplaceCoverage(true);
        when(fixture.repository.existsByOrganizationIdAndAccountIdAndKunyeIdAndLotIdAndStatus(
                fixture.organizationId, fixture.accountId, kunye.getId(), lot.getId(), HksLotAssociationStatus.ACTIVE))
                .thenReturn(true);

        assertThatThrownBy(() -> fixture.service.create(fixture.accountId,
                new CreateHksLotAssociationRequest(kunye.getId(), lot.getId(), new BigDecimal("10.000"), UnitOfMeasure.KG)))
                .isInstanceOf(HksConfigurationConflictException.class);
        verify(fixture.repository, never()).saveAndFlush(any());
    }

    @Test void createRejectsWhenTotalActiveCoverageWouldExceedThePhysicalLot() {
        Fixture fixture = new Fixture();
        HksKunye kunye = fixture.kunye();
        Lot lot = fixture.lot(new BigDecimal("50.000"), UnitOfMeasure.KG);
        fixture.stubKunyeLookup(kunye);
        fixture.stubLotLookup(lot);
        fixture.stubWorkplaceCoverage(true);
        when(fixture.repository.existsByOrganizationIdAndAccountIdAndKunyeIdAndLotIdAndStatus(
                any(), any(), any(), any(), any())).thenReturn(false);
        when(fixture.repository.sumActiveQuantityForLot(fixture.organizationId, lot.getId(), null))
                .thenReturn(new BigDecimal("45.000"));

        assertThatThrownBy(() -> fixture.service.create(fixture.accountId,
                new CreateHksLotAssociationRequest(kunye.getId(), lot.getId(), new BigDecimal("10.000"), UnitOfMeasure.KG)))
                .isInstanceOf(HksInvalidRequestException.class);
        verify(fixture.repository, never()).saveAndFlush(any());
    }

    @Test void releaseTransitionsStatusAndAuditsCancellation() {
        Fixture fixture = new Fixture();
        HksKunye kunye = fixture.kunye();
        Lot lot = fixture.lot(new BigDecimal("100.000"), UnitOfMeasure.KG);
        HksLotAssociation association = new HksLotAssociation(fixture.organization, fixture.account, kunye, lot,
                new BigDecimal("10.000"), UnitOfMeasure.KG, null, fixture.actor);
        UUID id = UUID.randomUUID();
        ReflectionTestUtils.setField(association, "id", id);
        when(fixture.repository.findForUpdate(id, fixture.organizationId)).thenReturn(Optional.of(association));
        fixture.stubKunyeLockAndCapacity(kunye, new BigDecimal("10.000"), BigDecimal.ZERO);

        HksLotAssociationResponse response = fixture.service.release(id, new ReleaseHksLotAssociationRequest("No longer valid"));

        assertThat(response.status()).isEqualTo(HksLotAssociationStatus.RELEASED);
        verify(fixture.auditService).record(eq(fixture.organizationId), eq(fixture.branchId), any(), eq(id),
                eq(AuditAction.CANCEL), any());
    }

    @Test void releaseRejectsWhenItWouldDropBelowAlreadyOccupiedRegulatoryAllocations() {
        // Regression: Phase 5C's HksKunyeAllocation locks the künye row before checking capacity;
        // release()/correct() must join that same lock discipline so a concurrent release can never
        // silently drop künye capacity below what has already been reserved/confirmed against it.
        Fixture fixture = new Fixture();
        HksKunye kunye = fixture.kunye();
        Lot lot = fixture.lot(new BigDecimal("100.000"), UnitOfMeasure.KG);
        HksLotAssociation association = new HksLotAssociation(fixture.organization, fixture.account, kunye, lot,
                new BigDecimal("10.000"), UnitOfMeasure.KG, null, fixture.actor);
        UUID id = UUID.randomUUID();
        ReflectionTestUtils.setField(association, "id", id);
        when(fixture.repository.findForUpdate(id, fixture.organizationId)).thenReturn(Optional.of(association));
        // Only 10 is actively associated (this row); releasing it would drop capacity to 0, but 6
        // is already occupied by a regulatory allocation against this künye.
        fixture.stubKunyeLockAndCapacity(kunye, new BigDecimal("10.000"), new BigDecimal("6.000"));

        assertThatThrownBy(() -> fixture.service.release(id, new ReleaseHksLotAssociationRequest("No longer valid")))
                .isInstanceOf(HksConfigurationConflictException.class);
        assertThat(association.getStatus()).isEqualTo(HksLotAssociationStatus.ACTIVE);
        verify(fixture.repository, never()).saveAndFlush(any());
        verifyNoInteractions(fixture.auditService);
    }

    @Test void releaseSucceedsRegardlessOfPastConfirmedAllocationsSincePhysicalProvenanceIsNowImmutable() {
        // Regression (Phase 5C Case B): a confirmed HksKunyeAllocation's physical proof is now an
        // immutable, per-physical-row HksKunyeAllocationLotBinding created at confirm() time, not a
        // live re-check of whether some OTHER active lot association still happens to exist. That
        // boolean re-check was disproven by Case B (an alternative ACTIVE lot can exist yet have far
        // too little physical quantity to actually support the confirmed amount), so release() must
        // no longer query HksKunyeAllocationRepository for CONFIRMED allocations at all - the only
        // remaining guard is the künye-wide capacity check, which this test isolates.
        Fixture fixture = new Fixture();
        HksKunye kunye = fixture.kunye();
        Lot lot = fixture.lot(new BigDecimal("100.000"), UnitOfMeasure.KG);
        HksLotAssociation association = new HksLotAssociation(fixture.organization, fixture.account, kunye, lot,
                new BigDecimal("10.000"), UnitOfMeasure.KG, null, fixture.actor);
        UUID id = UUID.randomUUID();
        ReflectionTestUtils.setField(association, "id", id);
        when(fixture.repository.findForUpdate(id, fixture.organizationId)).thenReturn(Optional.of(association));
        fixture.stubKunyeLockAndCapacity(kunye, new BigDecimal("10.000"), BigDecimal.ZERO);

        HksLotAssociationResponse response = fixture.service.release(id, new ReleaseHksLotAssociationRequest("No longer valid"));

        assertThat(response.status()).isEqualTo(HksLotAssociationStatus.RELEASED);
        verify(fixture.kunyeAllocationRepository, never()).findAllByOrganizationIdAndKunyeIdOrderByCreatedAtDesc(any(), any());
        verify(fixture.kunyeAllocationRepository, never()).findAllByOrganizationIdAndSaleItemIdOrderByCreatedAtDesc(any(), any());
    }

    @Test void correctCreatesANewActiveRowAndPreservesThePriorOneAsCorrected() {
        Fixture fixture = new Fixture();
        HksKunye kunye = fixture.kunye();
        Lot lot = fixture.lot(new BigDecimal("100.000"), UnitOfMeasure.KG);
        HksLotAssociation previous = new HksLotAssociation(fixture.organization, fixture.account, kunye, lot,
                new BigDecimal("10.000"), UnitOfMeasure.KG, null, fixture.actor);
        UUID previousId = UUID.randomUUID();
        ReflectionTestUtils.setField(previous, "id", previousId);
        when(fixture.repository.findForUpdate(previousId, fixture.organizationId)).thenReturn(Optional.of(previous));
        when(fixture.lotRepository.findForUpdate(lot.getId(), fixture.organizationId)).thenReturn(Optional.of(lot));
        when(fixture.repository.sumActiveQuantityForLot(fixture.organizationId, lot.getId(), previousId))
                .thenReturn(BigDecimal.ZERO);
        // Correction lowers 10.000 -> 8.000, a 2.000 reduction in this künye's active coverage.
        fixture.stubKunyeLockAndCapacity(kunye, new BigDecimal("10.000"), BigDecimal.ZERO);
        when(fixture.repository.saveAndFlush(any())).thenAnswer(fixture::persist);

        HksLotAssociationResponse response = fixture.service.correct(previousId,
                new CorrectHksLotAssociationRequest(new BigDecimal("8.000"), UnitOfMeasure.KG, "Measured quantity was wrong"));

        assertThat(previous.getStatus()).isEqualTo(HksLotAssociationStatus.CORRECTED);
        assertThat(response.status()).isEqualTo(HksLotAssociationStatus.ACTIVE);
        assertThat(response.correctsAssociationId()).isEqualTo(previousId);
        assertThat(response.associatedQuantity()).isEqualByComparingTo("8.000");
        verify(fixture.auditService).record(eq(fixture.organizationId), eq(fixture.branchId), any(), eq(previousId),
                eq(AuditAction.REVERSE), any());
        verify(fixture.auditService).record(eq(fixture.organizationId), eq(fixture.branchId), any(), any(),
                eq(AuditAction.CREATE), argThat(metadata -> previousId.equals(metadata.get("correctsAssociationId"))));
    }

    @Test void correctRejectsADownwardChangeThatWouldDropBelowAlreadyOccupiedRegulatoryAllocations() {
        Fixture fixture = new Fixture();
        HksKunye kunye = fixture.kunye();
        Lot lot = fixture.lot(new BigDecimal("100.000"), UnitOfMeasure.KG);
        HksLotAssociation previous = new HksLotAssociation(fixture.organization, fixture.account, kunye, lot,
                new BigDecimal("10.000"), UnitOfMeasure.KG, null, fixture.actor);
        UUID previousId = UUID.randomUUID();
        ReflectionTestUtils.setField(previous, "id", previousId);
        when(fixture.repository.findForUpdate(previousId, fixture.organizationId)).thenReturn(Optional.of(previous));
        when(fixture.lotRepository.findForUpdate(lot.getId(), fixture.organizationId)).thenReturn(Optional.of(lot));
        when(fixture.repository.sumActiveQuantityForLot(fixture.organizationId, lot.getId(), previousId))
                .thenReturn(BigDecimal.ZERO);
        // Correction lowers 10.000 -> 2.000 (an 8.000 reduction), but 5 is already occupied.
        fixture.stubKunyeLockAndCapacity(kunye, new BigDecimal("10.000"), new BigDecimal("5.000"));

        assertThatThrownBy(() -> fixture.service.correct(previousId,
                new CorrectHksLotAssociationRequest(new BigDecimal("2.000"), UnitOfMeasure.KG, "Measured quantity was wrong")))
                .isInstanceOf(HksConfigurationConflictException.class);
        assertThat(previous.getStatus()).isEqualTo(HksLotAssociationStatus.ACTIVE);
        verify(fixture.repository, never()).saveAndFlush(any());
    }

    @Test void correctRejectsADownwardChangeThatWouldDropBelowAlreadyConfirmedBindingsForThisLot() {
        // Phase 5D cross-phase gap: Phase 5C's per-künye/per-lot binding ceiling means a künye's
        // ACTIVE association quantity for a specific lot can already have CONFIRMED regulatory
        // evidence resting on it (an immutable HksKunyeAllocationLotBinding). A downward correction
        // must not leave the ACTIVE row asserting less than that already-proven amount, even when
        // künye-wide capacity (checked separately) would otherwise allow it.
        Fixture fixture = new Fixture();
        HksKunye kunye = fixture.kunye();
        Lot lot = fixture.lot(new BigDecimal("100.000"), UnitOfMeasure.KG);
        HksLotAssociation previous = new HksLotAssociation(fixture.organization, fixture.account, kunye, lot,
                new BigDecimal("10.000"), UnitOfMeasure.KG, null, fixture.actor);
        UUID previousId = UUID.randomUUID();
        ReflectionTestUtils.setField(previous, "id", previousId);
        when(fixture.repository.findForUpdate(previousId, fixture.organizationId)).thenReturn(Optional.of(previous));
        when(fixture.lotRepository.findForUpdate(lot.getId(), fixture.organizationId)).thenReturn(Optional.of(lot));
        when(fixture.repository.sumActiveQuantityForLot(fixture.organizationId, lot.getId(), previousId))
                .thenReturn(BigDecimal.ZERO);
        // Künye-wide capacity easily allows this correction (nothing else occupies capacity)...
        fixture.stubKunyeLockAndCapacity(kunye, new BigDecimal("10.000"), BigDecimal.ZERO);
        // ...but 7kg of this exact (künye, lot) pair is already CONFIRMED-bound, so correcting down
        // to 5kg would leave the ACTIVE row asserting less than what has already been proven.
        when(fixture.kunyeAllocationBindingRepository.sumBoundQuantityForKunyeAndLot(
                fixture.organizationId, kunye.getId(), lot.getId())).thenReturn(new BigDecimal("7.000"));

        assertThatThrownBy(() -> fixture.service.correct(previousId,
                new CorrectHksLotAssociationRequest(new BigDecimal("5.000"), UnitOfMeasure.KG, "Measured quantity was wrong")))
                .isInstanceOf(HksConfigurationConflictException.class);
        assertThat(previous.getStatus()).isEqualTo(HksLotAssociationStatus.ACTIVE);
        verify(fixture.repository, never()).saveAndFlush(any());
    }

    @Test void correctSucceedsWhenNewQuantityExactlyEqualsAlreadyConfirmedBindingsForThisLot() {
        // Boundary companion: shrinking exactly down to (never below) the already-confirmed amount
        // must be allowed - the guard is "not less than", not "must stay above".
        Fixture fixture = new Fixture();
        HksKunye kunye = fixture.kunye();
        Lot lot = fixture.lot(new BigDecimal("100.000"), UnitOfMeasure.KG);
        HksLotAssociation previous = new HksLotAssociation(fixture.organization, fixture.account, kunye, lot,
                new BigDecimal("10.000"), UnitOfMeasure.KG, null, fixture.actor);
        UUID previousId = UUID.randomUUID();
        ReflectionTestUtils.setField(previous, "id", previousId);
        when(fixture.repository.findForUpdate(previousId, fixture.organizationId)).thenReturn(Optional.of(previous));
        when(fixture.lotRepository.findForUpdate(lot.getId(), fixture.organizationId)).thenReturn(Optional.of(lot));
        when(fixture.repository.sumActiveQuantityForLot(fixture.organizationId, lot.getId(), previousId))
                .thenReturn(BigDecimal.ZERO);
        fixture.stubKunyeLockAndCapacity(kunye, new BigDecimal("10.000"), BigDecimal.ZERO);
        when(fixture.kunyeAllocationBindingRepository.sumBoundQuantityForKunyeAndLot(
                fixture.organizationId, kunye.getId(), lot.getId())).thenReturn(new BigDecimal("7.000"));
        when(fixture.repository.saveAndFlush(any())).thenAnswer(fixture::persist);

        HksLotAssociationResponse response = fixture.service.correct(previousId,
                new CorrectHksLotAssociationRequest(new BigDecimal("7.000"), UnitOfMeasure.KG, "Measured quantity was wrong"));

        assertThat(response.status()).isEqualTo(HksLotAssociationStatus.ACTIVE);
        assertThat(response.associatedQuantity()).isEqualByComparingTo("7.000");
    }

    @Test void findAllByLotRejectsALotFromAnotherTenantWithoutLeakingExistence() {
        Fixture fixture = new Fixture();
        UUID foreignLotId = UUID.randomUUID();
        when(fixture.lotRepository.findByIdAndOrganizationId(foreignLotId, fixture.organizationId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> fixture.service.findAllByLot(foreignLotId)).isInstanceOf(HksResourceNotFoundException.class);
    }

    @Test void createSurfacesUniqueConstraintRaceAsConfigurationConflict() {
        Fixture fixture = new Fixture();
        HksKunye kunye = fixture.kunye();
        Lot lot = fixture.lot(new BigDecimal("100.000"), UnitOfMeasure.KG);
        fixture.stubKunyeLookup(kunye);
        fixture.stubLotLookup(lot);
        fixture.stubWorkplaceCoverage(true);
        when(fixture.repository.existsByOrganizationIdAndAccountIdAndKunyeIdAndLotIdAndStatus(
                any(), any(), any(), any(), any())).thenReturn(false);
        when(fixture.repository.sumActiveQuantityForLot(any(), any(), any())).thenReturn(BigDecimal.ZERO);
        when(fixture.repository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("duplicate key"));

        assertThatThrownBy(() -> fixture.service.create(fixture.accountId,
                new CreateHksLotAssociationRequest(kunye.getId(), lot.getId(), new BigDecimal("10.000"), UnitOfMeasure.KG)))
                .isInstanceOf(HksConfigurationConflictException.class);
    }

    private static final class Fixture {
        final HksLotAssociationRepository repository = mock(HksLotAssociationRepository.class);
        final HksKunyeRepository kunyeRepository = mock(HksKunyeRepository.class);
        final HksKunyeAllocationRepository kunyeAllocationRepository = mock(HksKunyeAllocationRepository.class);
        final HksKunyeAllocationLotBindingRepository kunyeAllocationBindingRepository = mock(HksKunyeAllocationLotBindingRepository.class);
        final LotRepository lotRepository = mock(LotRepository.class);
        final HksAccountRepository accountRepository = mock(HksAccountRepository.class);
        final HksWorkplaceMappingRepository workplaceMappingRepository = mock(HksWorkplaceMappingRepository.class);
        final CurrentUser currentUser = mock(CurrentUser.class);
        final EntityManager entityManager = mock(EntityManager.class);
        final AuditService auditService = mock(AuditService.class);
        final UUID organizationId = UUID.randomUUID();
        final UUID accountId = UUID.randomUUID();
        final UUID branchId = UUID.randomUUID();
        final Organization organization = mock(Organization.class);
        final HksAccount account = mock(HksAccount.class);
        final Branch branch = mock(Branch.class);
        final AppUser actor = mock(AppUser.class);
        final HksLotAssociationService service;

        Fixture() {
            when(organization.getId()).thenReturn(organizationId);
            when(account.getId()).thenReturn(accountId);
            when(account.getOrganization()).thenReturn(organization);
            when(branch.getId()).thenReturn(branchId);
            when(currentUser.organizationId()).thenReturn(organizationId);
            when(currentUser.userId()).thenReturn(UUID.randomUUID());
            when(accountRepository.findByIdAndOrganizationId(accountId, organizationId)).thenReturn(Optional.of(account));
            when(entityManager.getReference(eq(AppUser.class), any())).thenReturn(actor);
            // Default: no künye has any CONFIRMED binding against any lot yet, so the new Phase 5D
            // cross-phase guard is a no-op unless a test explicitly stubs otherwise.
            when(kunyeAllocationBindingRepository.sumBoundQuantityForKunyeAndLot(any(), any(), any()))
                    .thenReturn(BigDecimal.ZERO);
            service = new HksLotAssociationService(repository, kunyeRepository, kunyeAllocationRepository,
                    kunyeAllocationBindingRepository, lotRepository, accountRepository, workplaceMappingRepository,
                    currentUser, entityManager, auditService);
        }

        HksKunye kunye() {
            HksKunye value = mock(HksKunye.class);
            when(value.getId()).thenReturn(UUID.randomUUID());
            when(value.getOrganization()).thenReturn(organization);
            when(value.getAccount()).thenReturn(account);
            return value;
        }

        Lot lot(BigDecimal receivedQuantity, UnitOfMeasure unit) {
            Lot value = mock(Lot.class);
            when(value.getId()).thenReturn(UUID.randomUUID());
            when(value.getOrganization()).thenReturn(organization);
            when(value.getBranch()).thenReturn(branch);
            when(value.getReceivedQuantity()).thenReturn(receivedQuantity);
            when(value.getUnit()).thenReturn(unit);
            return value;
        }

        void stubKunyeLookup(HksKunye kunye) {
            when(kunyeRepository.findByIdAndOrganizationId(kunye.getId(), organizationId)).thenReturn(Optional.of(kunye));
        }

        void stubLotLookup(Lot lot) {
            when(lotRepository.findForUpdate(lot.getId(), organizationId)).thenReturn(Optional.of(lot));
            when(lotRepository.findByIdAndOrganizationId(lot.getId(), organizationId)).thenReturn(Optional.of(lot));
        }

        /** Stubs the künye lock plus the two sums the release()/correct() capacity guard reads. */
        void stubKunyeLockAndCapacity(HksKunye kunye, BigDecimal activeQuantityForKunye, BigDecimal occupiedByAllocations) {
            when(kunyeRepository.findForUpdate(kunye.getId(), organizationId)).thenReturn(Optional.of(kunye));
            when(repository.sumActiveQuantityForKunye(organizationId, kunye.getId())).thenReturn(activeQuantityForKunye);
            when(kunyeAllocationRepository.sumOccupyingQuantityForKunye(organizationId, accountId, kunye.getId()))
                    .thenReturn(occupiedByAllocations);
        }

        void stubWorkplaceCoverage(boolean covered) {
            when(workplaceMappingRepository.existsByOrganizationIdAndAccountIdAndBranchIdAndActiveTrue(
                    organizationId, accountId, branchId)).thenReturn(covered);
        }

        Object persist(org.mockito.invocation.InvocationOnMock invocation) {
            HksLotAssociation association = invocation.getArgument(0);
            if (ReflectionTestUtils.getField(association, "id") == null) {
                ReflectionTestUtils.setField(association, "id", UUID.randomUUID());
            }
            return association;
        }
    }
}
