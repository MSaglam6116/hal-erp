package com.halerp.backend.hks.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.AuditAction;
import com.halerp.backend.hks.api.dto.*;
import com.halerp.backend.hks.domain.*;
import com.halerp.backend.hks.persistence.*;
import com.halerp.backend.organization.domain.Branch;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.inventory.domain.Lot;
import com.halerp.backend.sale.domain.Sale;
import com.halerp.backend.sale.domain.SaleItem;
import com.halerp.backend.sale.domain.SaleItemLotAllocation;
import com.halerp.backend.sale.domain.SaleStatus;
import com.halerp.backend.sale.persistence.SaleItemLotAllocationRepository;
import com.halerp.backend.sale.persistence.SaleItemRepository;
import com.halerp.backend.sale.persistence.SaleRepository;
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

/** Phase 5C service-layer capacity, idempotency, tenant/branch enforcement and lifecycle tests. */
class HksKunyeAllocationServiceTests {

    @Test void reserveCreatesAllocationWithinProvableCapacityAndAudits() {
        Fixture fixture = new Fixture();
        HksKunye kunye = fixture.kunye();
        SaleItem saleItem = fixture.saleItem(SaleStatus.DRAFT, UnitOfMeasure.KG);
        fixture.stubLookups(kunye, saleItem);
        fixture.stubCapacity(kunye, new BigDecimal("100.000"), new BigDecimal("100.000"));
        fixture.stubOccupied(kunye, BigDecimal.ZERO);
        fixture.stubNoExisting(kunye, saleItem);
        when(fixture.repository.saveAndFlush(any())).thenAnswer(fixture::persist);

        HksKunyeAllocationResponse response = fixture.service.reserve(fixture.accountId,
                new CreateHksKunyeAllocationRequest(kunye.getId(), saleItem.getId(), new BigDecimal("40.000"), UnitOfMeasure.KG));

        assertThat(response.status()).isEqualTo(HksKunyeAllocationStatus.RESERVED);
        assertThat(response.allocatedQuantity()).isEqualByComparingTo("40.000");
        ArgumentCaptor<Map> metadata = ArgumentCaptor.forClass(Map.class);
        verify(fixture.auditService).record(eq(fixture.organizationId), eq(fixture.branchId), any(), any(),
                eq(AuditAction.CREATE), metadata.capture());
        assertThat(metadata.getValue()).containsEntry("saleItemId", saleItem.getId()).containsEntry("kunyeId", kunye.getId());
    }

    @Test void reserveIsIdempotentForIdenticalRepeatedTerms() {
        Fixture fixture = new Fixture();
        HksKunye kunye = fixture.kunye();
        SaleItem saleItem = fixture.saleItem(SaleStatus.DRAFT, UnitOfMeasure.KG);
        fixture.stubLookups(kunye, saleItem);
        HksKunyeAllocation existing = new HksKunyeAllocation(fixture.organization, fixture.account, saleItem, kunye,
                new BigDecimal("40.000"), UnitOfMeasure.KG, fixture.actor);
        when(fixture.repository.findOccupyingByOrganizationIdAndAccountIdAndKunyeIdAndSaleItemId(
                fixture.organizationId, fixture.accountId, kunye.getId(), saleItem.getId())).thenReturn(Optional.of(existing));

        HksKunyeAllocationResponse response = fixture.service.reserve(fixture.accountId,
                new CreateHksKunyeAllocationRequest(kunye.getId(), saleItem.getId(), new BigDecimal("40.000"), UnitOfMeasure.KG));

        assertThat(response.allocatedQuantity()).isEqualByComparingTo("40.000");
        verify(fixture.repository, never()).saveAndFlush(any());
        verifyNoInteractions(fixture.auditService);
    }

    @Test void reserveRejectsConflictingTermsForSameSaleItemAndKunye() {
        Fixture fixture = new Fixture();
        HksKunye kunye = fixture.kunye();
        SaleItem saleItem = fixture.saleItem(SaleStatus.DRAFT, UnitOfMeasure.KG);
        fixture.stubLookups(kunye, saleItem);
        HksKunyeAllocation existing = new HksKunyeAllocation(fixture.organization, fixture.account, saleItem, kunye,
                new BigDecimal("40.000"), UnitOfMeasure.KG, fixture.actor);
        when(fixture.repository.findOccupyingByOrganizationIdAndAccountIdAndKunyeIdAndSaleItemId(
                fixture.organizationId, fixture.accountId, kunye.getId(), saleItem.getId())).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> fixture.service.reserve(fixture.accountId,
                new CreateHksKunyeAllocationRequest(kunye.getId(), saleItem.getId(), new BigDecimal("25.000"), UnitOfMeasure.KG)))
                .isInstanceOf(HksConfigurationConflictException.class);
        verify(fixture.repository, never()).saveAndFlush(any());
    }

    @Test void reserveRejectsAllocationAgainstACancelledSale() {
        Fixture fixture = new Fixture();
        HksKunye kunye = fixture.kunye();
        SaleItem saleItem = fixture.saleItem(SaleStatus.CANCELLED, UnitOfMeasure.KG);
        when(fixture.saleItemRepository.findByIdAndSale_Organization_Id(saleItem.getId(), fixture.organizationId))
                .thenReturn(Optional.of(saleItem));

        assertThatThrownBy(() -> fixture.service.reserve(fixture.accountId,
                new CreateHksKunyeAllocationRequest(kunye.getId(), saleItem.getId(), new BigDecimal("10.000"), UnitOfMeasure.KG)))
                .isInstanceOf(HksInvalidRequestException.class);
        verify(fixture.kunyeRepository, never()).findForUpdate(any(), any());
    }

    @Test void reserveRejectsWithoutActiveWorkplaceCoverage() {
        Fixture fixture = new Fixture();
        HksKunye kunye = fixture.kunye();
        SaleItem saleItem = fixture.saleItem(SaleStatus.DRAFT, UnitOfMeasure.KG);
        fixture.stubLookups(kunye, saleItem);
        when(fixture.workplaceMappingRepository.existsByOrganizationIdAndAccountIdAndBranchIdAndActiveTrue(
                fixture.organizationId, fixture.accountId, fixture.branchId)).thenReturn(false);

        assertThatThrownBy(() -> fixture.service.reserve(fixture.accountId,
                new CreateHksKunyeAllocationRequest(kunye.getId(), saleItem.getId(), new BigDecimal("10.000"), UnitOfMeasure.KG)))
                .isInstanceOf(HksInvalidRequestException.class);
        verify(fixture.repository, never()).saveAndFlush(any());
    }

    @Test void reserveRejectsUnitMismatchRatherThanAssumingEquivalence() {
        Fixture fixture = new Fixture();
        HksKunye kunye = fixture.kunye();
        SaleItem saleItem = fixture.saleItem(SaleStatus.DRAFT, UnitOfMeasure.KG);
        fixture.stubLookups(kunye, saleItem);

        assertThatThrownBy(() -> fixture.service.reserve(fixture.accountId,
                new CreateHksKunyeAllocationRequest(kunye.getId(), saleItem.getId(), new BigDecimal("10.000"), UnitOfMeasure.PIECE)))
                .isInstanceOf(HksInvalidRequestException.class);
        verify(fixture.repository, never()).saveAndFlush(any());
    }

    @Test void reserveBlocksAllocationWhenNoProvableCapacityEvidenceExists() {
        Fixture fixture = new Fixture();
        HksKunye kunye = fixture.kunye();
        SaleItem saleItem = fixture.saleItem(SaleStatus.DRAFT, UnitOfMeasure.KG);
        fixture.stubLookups(kunye, saleItem);
        fixture.stubNoExisting(kunye, saleItem);
        // No physical lot association evidence and no declared initial quantity: capacity is zero.
        fixture.stubCapacity(kunye, null, BigDecimal.ZERO);

        assertThatThrownBy(() -> fixture.service.reserve(fixture.accountId,
                new CreateHksKunyeAllocationRequest(kunye.getId(), saleItem.getId(), new BigDecimal("1.000"), UnitOfMeasure.KG)))
                .isInstanceOf(HksInvalidRequestException.class);
        verify(fixture.repository, never()).saveAndFlush(any());
    }

    @Test void reserveNeverTrustsInitialQuantityAloneAndCapsAtPhysicalEvidence() {
        Fixture fixture = new Fixture();
        HksKunye kunye = fixture.kunye();
        SaleItem saleItem = fixture.saleItem(SaleStatus.DRAFT, UnitOfMeasure.KG);
        fixture.stubLookups(kunye, saleItem);
        fixture.stubNoExisting(kunye, saleItem);
        // Künye declares 500 but only 20 is physically evidenced via ACTIVE lot associations.
        fixture.stubCapacity(kunye, new BigDecimal("500.000000000000"), new BigDecimal("20.000"));
        fixture.stubOccupied(kunye, BigDecimal.ZERO);

        assertThatThrownBy(() -> fixture.service.reserve(fixture.accountId,
                new CreateHksKunyeAllocationRequest(kunye.getId(), saleItem.getId(), new BigDecimal("21.000"), UnitOfMeasure.KG)))
                .isInstanceOf(HksInvalidRequestException.class);
    }

    @Test void reserveRejectsOversubscriptionAcrossExistingOccupyingAllocations() {
        Fixture fixture = new Fixture();
        HksKunye kunye = fixture.kunye();
        SaleItem saleItem = fixture.saleItem(SaleStatus.DRAFT, UnitOfMeasure.KG);
        fixture.stubLookups(kunye, saleItem);
        fixture.stubNoExisting(kunye, saleItem);
        fixture.stubCapacity(kunye, new BigDecimal("50.000"), new BigDecimal("50.000"));
        fixture.stubOccupied(kunye, new BigDecimal("45.000"));

        assertThatThrownBy(() -> fixture.service.reserve(fixture.accountId,
                new CreateHksKunyeAllocationRequest(kunye.getId(), saleItem.getId(), new BigDecimal("10.000"), UnitOfMeasure.KG)))
                .isInstanceOf(HksInvalidRequestException.class);
    }

    @Test void confirmRequiresTheUnderlyingSaleToBeCompleted() {
        Fixture fixture = new Fixture();
        HksKunye kunye = fixture.kunye();
        SaleItem saleItem = fixture.saleItem(SaleStatus.DRAFT, UnitOfMeasure.KG);
        HksKunyeAllocation allocation = new HksKunyeAllocation(fixture.organization, fixture.account, saleItem, kunye,
                new BigDecimal("10.000"), UnitOfMeasure.KG, fixture.actor);
        UUID id = UUID.randomUUID();
        ReflectionTestUtils.setField(allocation, "id", id);
        when(fixture.repository.findForUpdate(id, fixture.organizationId)).thenReturn(Optional.of(allocation));
        fixture.stubSaleLock(saleItem);

        assertThatThrownBy(() -> fixture.service.confirm(id)).isInstanceOf(HksInvalidRequestException.class);
        verify(fixture.repository, never()).saveAndFlush(any());
    }

    @Test void confirmSucceedsOnceSaleIsCompletedAndPhysicallyBacked() {
        Fixture fixture = new Fixture();
        HksKunye kunye = fixture.kunye();
        SaleItem saleItem = fixture.saleItem(SaleStatus.COMPLETED, UnitOfMeasure.KG);
        HksKunyeAllocation allocation = new HksKunyeAllocation(fixture.organization, fixture.account, saleItem, kunye,
                new BigDecimal("10.000"), UnitOfMeasure.KG, fixture.actor);
        UUID id = UUID.randomUUID();
        ReflectionTestUtils.setField(allocation, "id", id);
        when(fixture.repository.findForUpdate(id, fixture.organizationId)).thenReturn(Optional.of(allocation));
        fixture.stubSaleLock(saleItem);
        fixture.stubEligiblePhysicalProvenance(allocation, new BigDecimal("10.000"));

        HksKunyeAllocationResponse response = fixture.service.confirm(id);
        assertThat(response.status()).isEqualTo(HksKunyeAllocationStatus.CONFIRMED);
        verify(fixture.auditService).record(eq(fixture.organizationId), eq(fixture.branchId), any(), eq(id),
                eq(AuditAction.CONFIRM), any());
    }

    @Test void confirmRejectsWhenNoPhysicallyAllocatedLotIsActivelyAssociatedWithTheKunye() {
        // Regression: a RESERVED allocation must be verified against real physical provenance at
        // confirmation time, not just against künye-wide capacity.
        Fixture fixture = new Fixture();
        HksKunye kunye = fixture.kunye();
        SaleItem saleItem = fixture.saleItem(SaleStatus.COMPLETED, UnitOfMeasure.KG);
        HksKunyeAllocation allocation = new HksKunyeAllocation(fixture.organization, fixture.account, saleItem, kunye,
                new BigDecimal("10.000"), UnitOfMeasure.KG, fixture.actor);
        UUID id = UUID.randomUUID();
        ReflectionTestUtils.setField(allocation, "id", id);
        when(fixture.repository.findForUpdate(id, fixture.organizationId)).thenReturn(Optional.of(allocation));
        fixture.stubSaleLock(saleItem);
        fixture.stubNoEligiblePhysicalProvenance(allocation);

        assertThatThrownBy(() -> fixture.service.confirm(id)).isInstanceOf(HksInvalidRequestException.class);
        assertThat(allocation.getStatus()).isEqualTo(HksKunyeAllocationStatus.RESERVED);
        verify(fixture.repository, never()).saveAndFlush(any());
    }

    @Test void confirmRejectsWhenAllocatedQuantityExceedsEligiblePhysicalQuantity() {
        Fixture fixture = new Fixture();
        HksKunye kunye = fixture.kunye();
        SaleItem saleItem = fixture.saleItem(SaleStatus.COMPLETED, UnitOfMeasure.KG);
        HksKunyeAllocation allocation = new HksKunyeAllocation(fixture.organization, fixture.account, saleItem, kunye,
                new BigDecimal("10.000"), UnitOfMeasure.KG, fixture.actor);
        UUID id = UUID.randomUUID();
        ReflectionTestUtils.setField(allocation, "id", id);
        when(fixture.repository.findForUpdate(id, fixture.organizationId)).thenReturn(Optional.of(allocation));
        fixture.stubSaleLock(saleItem);
        // Only 4 of the sale item's physical quantity was drawn from a künye-associated lot.
        fixture.stubEligiblePhysicalProvenance(allocation, new BigDecimal("4.000"));

        assertThatThrownBy(() -> fixture.service.confirm(id)).isInstanceOf(HksInvalidRequestException.class);
        assertThat(allocation.getStatus()).isEqualTo(HksKunyeAllocationStatus.RESERVED);
    }

    @Test void confirmRejectsSecondKunyeWhenSharedLotRowIsAlreadyFullyBoundToAnotherKunye() {
        // Counterexample CASE A: Lot A (10kg) is ACTIVE-associated with both K1 and K2. K1 confirms
        // first and claims the full 10kg via an immutable HksKunyeAllocationLotBinding. K2 must NOT
        // also be able to confirm 10kg against that same physical row - the row's remaining
        // unclaimed quantity (10 - alreadyBound) is what confirm() must respect, not a per-künye or
        // whole-sale-item aggregate that cannot see the same physical row is already spoken for.
        Fixture fixture = new Fixture();
        HksKunye k2 = fixture.kunye();
        SaleItem saleItem = fixture.saleItem(SaleStatus.COMPLETED, UnitOfMeasure.KG);
        HksKunyeAllocation allocation = new HksKunyeAllocation(fixture.organization, fixture.account, saleItem, k2,
                new BigDecimal("10.000"), UnitOfMeasure.KG, fixture.actor);
        UUID id = UUID.randomUUID();
        ReflectionTestUtils.setField(allocation, "id", id);
        when(fixture.repository.findForUpdate(id, fixture.organizationId)).thenReturn(Optional.of(allocation));
        fixture.stubSaleLock(saleItem);
        Lot lotA = mock(Lot.class);
        when(lotA.getId()).thenReturn(UUID.randomUUID());
        SaleItemLotAllocation physicalA = mock(SaleItemLotAllocation.class);
        when(physicalA.getId()).thenReturn(UUID.randomUUID());
        when(physicalA.getLot()).thenReturn(lotA);
        when(physicalA.getQuantity()).thenReturn(new BigDecimal("10.000"));
        when(fixture.saleItemLotAllocationRepository.findAllBySaleItemIdIn(List.of(saleItem.getId())))
                .thenReturn(List.of(physicalA));
        fixture.stubActiveAssociation(k2, lotA, new BigDecimal("999999.000"));
        // K1 already bound the entirety of Lot A's 10kg to its own confirmed allocation.
        when(fixture.bindingRepository.sumBoundQuantityForPhysicalRow(fixture.organizationId, physicalA.getId()))
                .thenReturn(new BigDecimal("10.000"));

        assertThatThrownBy(() -> fixture.service.confirm(id)).isInstanceOf(HksInvalidRequestException.class);
        assertThat(allocation.getStatus()).isEqualTo(HksKunyeAllocationStatus.RESERVED);
        verify(fixture.repository, never()).saveAndFlush(any());
        verify(fixture.bindingRepository, never()).saveAll(any());
    }

    @Test void confirmSucceedsAndRecordsAnImmutableBindingWhenThisKunyeIsFirstToClaimTheRow() {
        // Companion happy path to Case A: when no other künye has yet bound anything against this
        // physical row, this künye's confirm() succeeds and persists exactly one binding for the
        // quantity it drew.
        Fixture fixture = new Fixture();
        HksKunye k1 = fixture.kunye();
        SaleItem saleItem = fixture.saleItem(SaleStatus.COMPLETED, UnitOfMeasure.KG);
        HksKunyeAllocation allocation = new HksKunyeAllocation(fixture.organization, fixture.account, saleItem, k1,
                new BigDecimal("10.000"), UnitOfMeasure.KG, fixture.actor);
        UUID id = UUID.randomUUID();
        ReflectionTestUtils.setField(allocation, "id", id);
        when(fixture.repository.findForUpdate(id, fixture.organizationId)).thenReturn(Optional.of(allocation));
        fixture.stubSaleLock(saleItem);
        fixture.stubEligiblePhysicalProvenance(allocation, new BigDecimal("10.000"));

        HksKunyeAllocationResponse response = fixture.service.confirm(id);

        assertThat(response.status()).isEqualTo(HksKunyeAllocationStatus.CONFIRMED);
        ArgumentCaptor<List<HksKunyeAllocationLotBinding>> bindings = ArgumentCaptor.forClass(List.class);
        verify(fixture.bindingRepository).saveAll(bindings.capture());
        assertThat(bindings.getValue()).hasSize(1);
        assertThat(bindings.getValue().get(0).getBoundQuantity()).isEqualByComparingTo("10.000");
    }

    @Test void confirmDrawsAcrossMultiplePhysicalRowsWhenTheFirstEligibleRowIsOnlyPartiallyAvailable() {
        // A single künye allocation may need to draw from more than one physical row: the first
        // eligible row only has partial unclaimed quantity left (already partly bound elsewhere),
        // so the algorithm must continue to the next eligible row to cover the remainder.
        Fixture fixture = new Fixture();
        HksKunye kunye = fixture.kunye();
        SaleItem saleItem = fixture.saleItem(SaleStatus.COMPLETED, UnitOfMeasure.KG);
        HksKunyeAllocation allocation = new HksKunyeAllocation(fixture.organization, fixture.account, saleItem, kunye,
                new BigDecimal("10.000"), UnitOfMeasure.KG, fixture.actor);
        UUID id = UUID.randomUUID();
        ReflectionTestUtils.setField(allocation, "id", id);
        when(fixture.repository.findForUpdate(id, fixture.organizationId)).thenReturn(Optional.of(allocation));
        fixture.stubSaleLock(saleItem);

        Lot lotA = mock(Lot.class);
        when(lotA.getId()).thenReturn(UUID.randomUUID());
        SaleItemLotAllocation physicalA = mock(SaleItemLotAllocation.class);
        UUID physicalAId = UUID.randomUUID();
        when(physicalA.getId()).thenReturn(physicalAId);
        when(physicalA.getLot()).thenReturn(lotA);
        when(physicalA.getQuantity()).thenReturn(new BigDecimal("10.000"));
        Lot lotB = mock(Lot.class);
        when(lotB.getId()).thenReturn(UUID.randomUUID());
        SaleItemLotAllocation physicalB = mock(SaleItemLotAllocation.class);
        UUID physicalBId = UUID.randomUUID();
        when(physicalB.getId()).thenReturn(physicalBId);
        when(physicalB.getLot()).thenReturn(lotB);
        when(physicalB.getQuantity()).thenReturn(new BigDecimal("10.000"));
        // Deterministic ordering is by SaleItemLotAllocation id: force A before B regardless of mock creation order.
        List<SaleItemLotAllocation> ordered = physicalAId.compareTo(physicalBId) <= 0
                ? List.of(physicalA, physicalB) : List.of(physicalB, physicalA);
        when(fixture.saleItemLotAllocationRepository.findAllBySaleItemIdIn(List.of(saleItem.getId())))
                .thenReturn(ordered);
        fixture.stubActiveAssociation(kunye, lotA, new BigDecimal("999999.000"));
        fixture.stubActiveAssociation(kunye, lotB, new BigDecimal("999999.000"));
        // Row A already has 8kg bound elsewhere, leaving only 2kg unclaimed; row B is fully unclaimed.
        when(fixture.bindingRepository.sumBoundQuantityForPhysicalRow(fixture.organizationId, physicalAId))
                .thenReturn(new BigDecimal("8.000"));
        when(fixture.bindingRepository.sumBoundQuantityForPhysicalRow(fixture.organizationId, physicalBId))
                .thenReturn(BigDecimal.ZERO);

        HksKunyeAllocationResponse response = fixture.service.confirm(id);

        assertThat(response.status()).isEqualTo(HksKunyeAllocationStatus.CONFIRMED);
        ArgumentCaptor<List<HksKunyeAllocationLotBinding>> bindings = ArgumentCaptor.forClass(List.class);
        verify(fixture.bindingRepository).saveAll(bindings.capture());
        BigDecimal totalDrawn = bindings.getValue().stream().map(HksKunyeAllocationLotBinding::getBoundQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(totalDrawn).isEqualByComparingTo("10.000");
    }

    @Test void confirmRejectsWhenKunyesOwnAssociationForThatLotIsNarrowerThanThePhysicalDelivery() {
        // Counterexample (per-künye/per-lot cap): K1 is ACTIVE-associated with only 3kg of Lot A,
        // and separately with 20kg of Lot B (irrelevant here - this sale never touches Lot B). The
        // sale physically fulfills the full 10kg from Lot A alone. K1 must not be able to confirm
        // 10kg using Lot A: its provable coverage from that specific lot is at most 3kg, regardless
        // of how much künye-wide capacity it holds elsewhere.
        Fixture fixture = new Fixture();
        HksKunye k1 = fixture.kunye();
        SaleItem saleItem = fixture.saleItem(SaleStatus.COMPLETED, UnitOfMeasure.KG);
        HksKunyeAllocation allocation = new HksKunyeAllocation(fixture.organization, fixture.account, saleItem, k1,
                new BigDecimal("10.000"), UnitOfMeasure.KG, fixture.actor);
        UUID id = UUID.randomUUID();
        ReflectionTestUtils.setField(allocation, "id", id);
        when(fixture.repository.findForUpdate(id, fixture.organizationId)).thenReturn(Optional.of(allocation));
        fixture.stubSaleLock(saleItem);
        Lot lotA = mock(Lot.class);
        when(lotA.getId()).thenReturn(UUID.randomUUID());
        SaleItemLotAllocation physicalA = mock(SaleItemLotAllocation.class);
        when(physicalA.getId()).thenReturn(UUID.randomUUID());
        when(physicalA.getLot()).thenReturn(lotA);
        when(physicalA.getQuantity()).thenReturn(new BigDecimal("10.000"));
        when(fixture.saleItemLotAllocationRepository.findAllBySaleItemIdIn(List.of(saleItem.getId())))
                .thenReturn(List.of(physicalA));
        // K1 is ACTIVE-associated with only 3kg of Lot A - the physical row itself has 10kg
        // unclaimed, but the künye/lot association ceiling is the binding constraint here.
        fixture.stubActiveAssociation(k1, lotA, new BigDecimal("3.000"));

        assertThatThrownBy(() -> fixture.service.confirm(id)).isInstanceOf(HksInvalidRequestException.class);
        assertThat(allocation.getStatus()).isEqualTo(HksKunyeAllocationStatus.RESERVED);
        verify(fixture.repository, never()).saveAndFlush(any());
        verify(fixture.bindingRepository, never()).saveAll(any());
    }

    @Test void confirmSucceedsUpToExactlyTheKunyesOwnAssociationQuantityForThatLot() {
        // Companion to the counterexample above: a request for exactly the 3kg K1's association
        // with Lot A actually supports must succeed and bind exactly 3kg - proving the ceiling is
        // the association's own quantity, not some other accidental limit.
        Fixture fixture = new Fixture();
        HksKunye k1 = fixture.kunye();
        SaleItem saleItem = fixture.saleItem(SaleStatus.COMPLETED, UnitOfMeasure.KG);
        HksKunyeAllocation allocation = new HksKunyeAllocation(fixture.organization, fixture.account, saleItem, k1,
                new BigDecimal("3.000"), UnitOfMeasure.KG, fixture.actor);
        UUID id = UUID.randomUUID();
        ReflectionTestUtils.setField(allocation, "id", id);
        when(fixture.repository.findForUpdate(id, fixture.organizationId)).thenReturn(Optional.of(allocation));
        fixture.stubSaleLock(saleItem);
        Lot lotA = mock(Lot.class);
        when(lotA.getId()).thenReturn(UUID.randomUUID());
        SaleItemLotAllocation physicalA = mock(SaleItemLotAllocation.class);
        when(physicalA.getId()).thenReturn(UUID.randomUUID());
        when(physicalA.getLot()).thenReturn(lotA);
        when(physicalA.getQuantity()).thenReturn(new BigDecimal("10.000"));
        when(fixture.saleItemLotAllocationRepository.findAllBySaleItemIdIn(List.of(saleItem.getId())))
                .thenReturn(List.of(physicalA));
        fixture.stubActiveAssociation(k1, lotA, new BigDecimal("3.000"));

        HksKunyeAllocationResponse response = fixture.service.confirm(id);

        assertThat(response.status()).isEqualTo(HksKunyeAllocationStatus.CONFIRMED);
        ArgumentCaptor<List<HksKunyeAllocationLotBinding>> bindings = ArgumentCaptor.forClass(List.class);
        verify(fixture.bindingRepository).saveAll(bindings.capture());
        assertThat(bindings.getValue()).hasSize(1);
        assertThat(bindings.getValue().get(0).getBoundQuantity()).isEqualByComparingTo("3.000");
    }

    @Test void confirmRejectsWhenKunyesOwnAssociationForThatLotIsAlreadyExhaustedByAnEarlierSaleItem() {
        // The per-künye/per-lot ceiling is künye-wide across every sale item, not a fresh allowance
        // per sale: if K1 already has 3kg of CONFIRMED coverage from Lot A (its full association
        // quantity) via a DIFFERENT sale item, a second sale item drawing from the very same lot
        // must find zero remaining association headroom, even though the physical row itself
        // (this sale item's own SaleItemLotAllocation) is untouched.
        Fixture fixture = new Fixture();
        HksKunye k1 = fixture.kunye();
        SaleItem saleItem = fixture.saleItem(SaleStatus.COMPLETED, UnitOfMeasure.KG);
        HksKunyeAllocation allocation = new HksKunyeAllocation(fixture.organization, fixture.account, saleItem, k1,
                new BigDecimal("3.000"), UnitOfMeasure.KG, fixture.actor);
        UUID id = UUID.randomUUID();
        ReflectionTestUtils.setField(allocation, "id", id);
        when(fixture.repository.findForUpdate(id, fixture.organizationId)).thenReturn(Optional.of(allocation));
        fixture.stubSaleLock(saleItem);
        Lot lotA = mock(Lot.class);
        when(lotA.getId()).thenReturn(UUID.randomUUID());
        SaleItemLotAllocation physicalA = mock(SaleItemLotAllocation.class);
        when(physicalA.getId()).thenReturn(UUID.randomUUID());
        when(physicalA.getLot()).thenReturn(lotA);
        when(physicalA.getQuantity()).thenReturn(new BigDecimal("10.000"));
        when(fixture.saleItemLotAllocationRepository.findAllBySaleItemIdIn(List.of(saleItem.getId())))
                .thenReturn(List.of(physicalA));
        fixture.stubActiveAssociation(k1, lotA, new BigDecimal("3.000"));
        // K1's entire 3kg association with Lot A was already claimed by a prior sale item's binding.
        when(fixture.bindingRepository.sumBoundQuantityForKunyeAndLot(fixture.organizationId, k1.getId(), lotA.getId()))
                .thenReturn(new BigDecimal("3.000"));

        assertThatThrownBy(() -> fixture.service.confirm(id)).isInstanceOf(HksInvalidRequestException.class);
        assertThat(allocation.getStatus()).isEqualTo(HksKunyeAllocationStatus.RESERVED);
        verify(fixture.bindingRepository, never()).saveAll(any());
    }

    @Test void releaseTransitionsStatusAndAuditsCancellation() {
        Fixture fixture = new Fixture();
        HksKunye kunye = fixture.kunye();
        SaleItem saleItem = fixture.saleItem(SaleStatus.DRAFT, UnitOfMeasure.KG);
        HksKunyeAllocation allocation = new HksKunyeAllocation(fixture.organization, fixture.account, saleItem, kunye,
                new BigDecimal("10.000"), UnitOfMeasure.KG, fixture.actor);
        UUID id = UUID.randomUUID();
        ReflectionTestUtils.setField(allocation, "id", id);
        when(fixture.repository.findForUpdate(id, fixture.organizationId)).thenReturn(Optional.of(allocation));

        HksKunyeAllocationResponse response = fixture.service.release(id, new ReleaseHksKunyeAllocationRequest("No longer needed"));
        assertThat(response.status()).isEqualTo(HksKunyeAllocationStatus.RELEASED);
        verify(fixture.auditService).record(eq(fixture.organizationId), eq(fixture.branchId), any(), eq(id),
                eq(AuditAction.CANCEL), any());
    }

    @Test void reverseRequiresTheUnderlyingSaleToBeCancelled() {
        Fixture fixture = new Fixture();
        HksKunye kunye = fixture.kunye();
        SaleItem saleItem = fixture.saleItem(SaleStatus.COMPLETED, UnitOfMeasure.KG);
        HksKunyeAllocation allocation = new HksKunyeAllocation(fixture.organization, fixture.account, saleItem, kunye,
                new BigDecimal("10.000"), UnitOfMeasure.KG, fixture.actor);
        allocation.confirm(java.time.Instant.now());
        UUID id = UUID.randomUUID();
        ReflectionTestUtils.setField(allocation, "id", id);
        when(fixture.repository.findForUpdate(id, fixture.organizationId)).thenReturn(Optional.of(allocation));
        fixture.stubSaleLock(saleItem);

        assertThatThrownBy(() -> fixture.service.reverse(id, new ReverseHksKunyeAllocationRequest("Sale was cancelled")))
                .isInstanceOf(HksInvalidRequestException.class);
        verify(fixture.repository, never()).saveAndFlush(any());
    }

    @Test void reverseSucceedsOnceSaleIsCancelledAndAudits() {
        Fixture fixture = new Fixture();
        HksKunye kunye = fixture.kunye();
        SaleItem saleItem = fixture.saleItem(SaleStatus.COMPLETED, UnitOfMeasure.KG);
        HksKunyeAllocation allocation = new HksKunyeAllocation(fixture.organization, fixture.account, saleItem, kunye,
                new BigDecimal("10.000"), UnitOfMeasure.KG, fixture.actor);
        allocation.confirm(java.time.Instant.now());
        UUID id = UUID.randomUUID();
        ReflectionTestUtils.setField(allocation, "id", id);
        when(fixture.repository.findForUpdate(id, fixture.organizationId)).thenReturn(Optional.of(allocation));
        fixture.stubSaleLock(saleItem);
        // The sale has since been cancelled - flip the shared mock's dynamic status answer.
        fixture.saleStatus = SaleStatus.CANCELLED;

        HksKunyeAllocationResponse response = fixture.service.reverse(id, new ReverseHksKunyeAllocationRequest("Sale was cancelled"));
        assertThat(response.status()).isEqualTo(HksKunyeAllocationStatus.REVERSED);
        verify(fixture.auditService).record(eq(fixture.organizationId), eq(fixture.branchId), any(), eq(id),
                eq(AuditAction.REVERSE), any());
    }

    @Test void findAllBySaleItemRejectsASaleItemFromAnotherTenant() {
        Fixture fixture = new Fixture();
        UUID foreignSaleItemId = UUID.randomUUID();
        when(fixture.saleItemRepository.findByIdAndSale_Organization_Id(foreignSaleItemId, fixture.organizationId))
                .thenReturn(Optional.empty());
        assertThatThrownBy(() -> fixture.service.findAllBySaleItem(foreignSaleItemId)).isInstanceOf(HksResourceNotFoundException.class);
    }

    @Test void reserveSurfacesUniqueConstraintRaceAsConfigurationConflict() {
        Fixture fixture = new Fixture();
        HksKunye kunye = fixture.kunye();
        SaleItem saleItem = fixture.saleItem(SaleStatus.DRAFT, UnitOfMeasure.KG);
        fixture.stubLookups(kunye, saleItem);
        fixture.stubNoExisting(kunye, saleItem);
        fixture.stubCapacity(kunye, new BigDecimal("100.000"), new BigDecimal("100.000"));
        fixture.stubOccupied(kunye, BigDecimal.ZERO);
        when(fixture.repository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("duplicate key"));

        assertThatThrownBy(() -> fixture.service.reserve(fixture.accountId,
                new CreateHksKunyeAllocationRequest(kunye.getId(), saleItem.getId(), new BigDecimal("10.000"), UnitOfMeasure.KG)))
                .isInstanceOf(HksConfigurationConflictException.class);
    }

    /** Note: reverseSucceedsOnceSaleIsCancelledAndAudits mutates this stub via a Mockito answer to flip mid-test. */
    private static final class Fixture {
        final HksKunyeAllocationRepository repository = mock(HksKunyeAllocationRepository.class);
        final HksKunyeRepository kunyeRepository = mock(HksKunyeRepository.class);
        final HksLotAssociationRepository lotAssociationRepository = mock(HksLotAssociationRepository.class);
        final HksAccountRepository accountRepository = mock(HksAccountRepository.class);
        final HksWorkplaceMappingRepository workplaceMappingRepository = mock(HksWorkplaceMappingRepository.class);
        final SaleItemRepository saleItemRepository = mock(SaleItemRepository.class);
        final SaleItemLotAllocationRepository saleItemLotAllocationRepository = mock(SaleItemLotAllocationRepository.class);
        final HksKunyeAllocationLotBindingRepository bindingRepository = mock(HksKunyeAllocationLotBindingRepository.class);
        final SaleRepository saleRepository = mock(SaleRepository.class);
        final HksRusumCalculationService rusumCalculation = mock(HksRusumCalculationService.class);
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
        final HksKunyeAllocationService service;
        SaleStatus saleStatus;

        Fixture() {
            when(organization.getId()).thenReturn(organizationId);
            when(account.getId()).thenReturn(accountId);
            when(account.getOrganization()).thenReturn(organization);
            when(branch.getId()).thenReturn(branchId);
            when(currentUser.organizationId()).thenReturn(organizationId);
            when(currentUser.userId()).thenReturn(UUID.randomUUID());
            when(accountRepository.findByIdAndOrganizationId(accountId, organizationId)).thenReturn(Optional.of(account));
            when(entityManager.getReference(eq(AppUser.class), any())).thenReturn(actor);
            when(workplaceMappingRepository.existsByOrganizationIdAndAccountIdAndBranchIdAndActiveTrue(
                    organizationId, accountId, branchId)).thenReturn(true);
            // Default: no physical row has been bound by any other künye yet, and no künye has
            // bound anything against any lot yet, so both ledger checks are a no-op unless a test
            // explicitly stubs otherwise (e.g. Case A / the per-künye-per-lot cap tests).
            when(bindingRepository.sumBoundQuantityForPhysicalRow(any(), any())).thenReturn(BigDecimal.ZERO);
            when(bindingRepository.sumBoundQuantityForKunyeAndLot(any(), any(), any())).thenReturn(BigDecimal.ZERO);
            service = new HksKunyeAllocationService(repository, kunyeRepository, lotAssociationRepository,
                    accountRepository, workplaceMappingRepository, saleItemRepository, saleItemLotAllocationRepository,
                    bindingRepository, saleRepository, rusumCalculation, currentUser, entityManager, auditService);
        }

        HksKunye kunye() {
            HksKunye value = mock(HksKunye.class);
            when(value.getId()).thenReturn(UUID.randomUUID());
            when(value.getOrganization()).thenReturn(organization);
            when(value.getAccount()).thenReturn(account);
            return value;
        }

        SaleItem saleItem(SaleStatus status, UnitOfMeasure unit) {
            saleStatus = status;
            Sale sale = mock(Sale.class);
            when(sale.getId()).thenReturn(UUID.randomUUID());
            when(sale.getOrganization()).thenReturn(organization);
            when(sale.getBranch()).thenReturn(branch);
            when(sale.getStatus()).thenAnswer(invocation -> saleStatus);
            SaleItem value = mock(SaleItem.class);
            when(value.getId()).thenReturn(UUID.randomUUID());
            when(value.getSale()).thenReturn(sale);
            when(value.getUnit()).thenReturn(unit);
            return value;
        }

        void stubLookups(HksKunye kunye, SaleItem saleItem) {
            when(saleItemRepository.findByIdAndSale_Organization_Id(saleItem.getId(), organizationId)).thenReturn(Optional.of(saleItem));
            when(kunyeRepository.findForUpdate(kunye.getId(), organizationId)).thenReturn(Optional.of(kunye));
        }

        /** Locks the same Sale mock reachable from this sale item's own getSale() reference. */
        void stubSaleLock(SaleItem saleItem) {
            // Precompute before stubbing: calling a mock method again inside thenReturn(...) while a
            // when(...) stub is still open triggers Mockito's UnfinishedStubbingException.
            Sale sale = saleItem.getSale();
            when(saleRepository.findByIdForUpdate(sale.getId())).thenReturn(Optional.of(sale));
        }

        /** Backs a künye allocation's sale item with a physical lot allocation eligible via an ACTIVE HksLotAssociation. */
        void stubEligiblePhysicalProvenance(HksKunyeAllocation allocation, BigDecimal physicalQuantity) {
            Lot lot = mock(Lot.class);
            when(lot.getId()).thenReturn(UUID.randomUUID());
            SaleItemLotAllocation physical = mock(SaleItemLotAllocation.class);
            when(physical.getId()).thenReturn(UUID.randomUUID());
            when(physical.getLot()).thenReturn(lot);
            when(physical.getQuantity()).thenReturn(physicalQuantity);
            when(saleItemLotAllocationRepository.findAllBySaleItemIdIn(List.of(allocation.getSaleItem().getId())))
                    .thenReturn(List.of(physical));
            // A generously large association cap so these generic tests are constrained only by the
            // physical row's own quantity, not by the per-künye/per-lot ceiling (see the dedicated
            // 3kg/10kg counterexample test for that ceiling specifically).
            stubActiveAssociation(allocation.getKunye(), lot, new BigDecimal("999999.000"));
        }

        /** Sale item has physical lot allocation(s), but none of them are actively associated with the künye. */
        void stubNoEligiblePhysicalProvenance(HksKunyeAllocation allocation) {
            Lot lot = mock(Lot.class);
            when(lot.getId()).thenReturn(UUID.randomUUID());
            SaleItemLotAllocation physical = mock(SaleItemLotAllocation.class);
            when(physical.getId()).thenReturn(UUID.randomUUID());
            when(physical.getLot()).thenReturn(lot);
            when(physical.getQuantity()).thenReturn(new BigDecimal("999.000"));
            when(saleItemLotAllocationRepository.findAllBySaleItemIdIn(List.of(allocation.getSaleItem().getId())))
                    .thenReturn(List.of(physical));
            // No ACTIVE association is stubbed for (künye, lot): the unlocked lookup naturally
            // returns Optional.empty(), so this lot is never even a locking candidate.
        }

        /**
         * Stubs an ACTIVE HksLotAssociation between {@code kunye} and {@code lot} with the given
         * associatedQuantity cap, discoverable by confirm()'s unlocked candidate lookup and then
         * re-fetchable (still ACTIVE, same instance) by its id-based pessimistic lock.
         */
        HksLotAssociation stubActiveAssociation(HksKunye kunye, Lot lot, BigDecimal associatedQuantity) {
            HksLotAssociation association = mock(HksLotAssociation.class);
            UUID associationId = UUID.randomUUID();
            when(association.getId()).thenReturn(associationId);
            when(association.getLot()).thenReturn(lot);
            when(association.getStatus()).thenReturn(HksLotAssociationStatus.ACTIVE);
            when(association.getAssociatedQuantity()).thenReturn(associatedQuantity);
            when(lotAssociationRepository.findByOrganizationIdAndAccountIdAndKunyeIdAndLotIdAndStatus(
                    organizationId, accountId, kunye.getId(), lot.getId(), HksLotAssociationStatus.ACTIVE))
                    .thenReturn(Optional.of(association));
            when(lotAssociationRepository.findForUpdate(associationId, organizationId)).thenReturn(Optional.of(association));
            return association;
        }

        void stubNoExisting(HksKunye kunye, SaleItem saleItem) {
            when(repository.findOccupyingByOrganizationIdAndAccountIdAndKunyeIdAndSaleItemId(
                    organizationId, accountId, kunye.getId(), saleItem.getId())).thenReturn(Optional.empty());
        }

        void stubCapacity(HksKunye kunye, BigDecimal initialQuantity, BigDecimal activeAssociationSum) {
            when(kunye.getInitialQuantity()).thenReturn(initialQuantity);
            when(lotAssociationRepository.sumActiveQuantityForKunye(organizationId, kunye.getId())).thenReturn(activeAssociationSum);
        }

        void stubOccupied(HksKunye kunye, BigDecimal occupied) {
            when(repository.sumOccupyingQuantityForKunye(organizationId, accountId, kunye.getId())).thenReturn(occupied);
        }

        Object persist(org.mockito.invocation.InvocationOnMock invocation) {
            HksKunyeAllocation allocation = invocation.getArgument(0);
            if (ReflectionTestUtils.getField(allocation, "id") == null) {
                ReflectionTestUtils.setField(allocation, "id", UUID.randomUUID());
            }
            return allocation;
        }
    }
}
