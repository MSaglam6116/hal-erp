package com.halerp.backend.settlement.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.AuditAction;
import com.halerp.backend.financial.application.FinancialLedgerService;
import com.halerp.backend.financial.domain.FinancialMovementType;
import com.halerp.backend.financial.domain.FinancialPartyType;
import com.halerp.backend.inventory.domain.Lot;
import com.halerp.backend.organization.domain.Branch;
import com.halerp.backend.organization.domain.BusinessMode;
import com.halerp.backend.organization.domain.Company;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.producer.domain.Producer;
import com.halerp.backend.producer.persistence.ProducerRepository;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.sale.domain.Sale;
import com.halerp.backend.sale.domain.SaleItem;
import com.halerp.backend.sale.domain.SaleItemLotAllocation;
import com.halerp.backend.sale.persistence.SaleItemLotAllocationRepository;
import com.halerp.backend.sale.persistence.SaleRepository;
import com.halerp.backend.sale.domain.SaleStatus;
import com.halerp.backend.settlement.api.dto.*;
import com.halerp.backend.settlement.domain.*;
import com.halerp.backend.settlement.persistence.*;
import com.halerp.backend.shared.security.AccessControlService;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ProducerSettlementServiceTests {
    private final ProducerConsignmentSettlementRepository settlements = mock(ProducerConsignmentSettlementRepository.class);
    private final ProducerSettlementLineRepository lines = mock(ProducerSettlementLineRepository.class);
    private final SettlementDeductionRepository deductions = mock(SettlementDeductionRepository.class);
    private final SaleItemLotAllocationRepository allocationRepository = mock(SaleItemLotAllocationRepository.class);
    private final SaleRepository saleRepository = mock(SaleRepository.class);
    private final BranchRepository branchRepository = mock(BranchRepository.class);
    private final ProducerRepository producerRepository = mock(ProducerRepository.class);
    private final FinancialLedgerService financialLedgerService = mock(FinancialLedgerService.class);
    private final AuditService auditService = mock(AuditService.class);
    private final CurrentUser currentUser = mock(CurrentUser.class);
    private final AccessControlService accessControl = mock(AccessControlService.class);
    private final EntityManager entityManager = mock(EntityManager.class);
    private final ProducerSettlementService service = new ProducerSettlementService(settlements, lines, deductions,
            allocationRepository, saleRepository, branchRepository, producerRepository, financialLedgerService, auditService,
            currentUser, accessControl, entityManager);

    private final UUID organizationId = UUID.randomUUID();
    private final UUID branchId = UUID.randomUUID();
    private final UUID producerId = UUID.randomUUID();
    private final Organization organization = mock(Organization.class);
    private final Company company = mock(Company.class);
    private final Branch branch = mock(Branch.class);
    private final Producer producer = mock(Producer.class);
    private final AppUser actor = mock(AppUser.class);
    private final AtomicInteger settlementNumberSequence = new AtomicInteger();

    {
        when(organization.getId()).thenReturn(organizationId);
        when(company.getOrganization()).thenReturn(organization);
        when(branch.getCompany()).thenReturn(company);
        when(branch.getId()).thenReturn(branchId);
        when(branch.isActive()).thenReturn(true);
        when(company.isActive()).thenReturn(true);
        when(organization.isActive()).thenReturn(true);
        when(producer.getOrganization()).thenReturn(organization);
        when(producer.getId()).thenReturn(producerId);
        when(producer.isActive()).thenReturn(true);
        when(currentUser.organizationId()).thenReturn(organizationId);
        when(currentUser.userId()).thenReturn(UUID.randomUUID());
        when(accessControl.branch(branchId)).thenReturn(true);
        when(entityManager.getReference(eq(AppUser.class), any())).thenReturn(actor);
        when(producerRepository.findById(producerId)).thenReturn(Optional.of(producer));
        when(branchRepository.findByIdForUpdate(branchId)).thenReturn(Optional.of(branch));
        when(branchRepository.findById(branchId)).thenReturn(Optional.of(branch));
        when(deductions.findAllBySettlement_IdOrderByCreatedAtAsc(any())).thenReturn(List.of());
        // Mirrors the real business_number_guard DB trigger (V50): settlementNumber is a
        // @Generated(event = INSERT) column, populated by Hibernate only on a genuine flush against
        // a real schema. With settlements mocked, saveAndFlush() must simulate that population itself
        // - otherwise every Map.of(...) audit-metadata call downstream of it throws on the still-null
        // value, exactly as production code would never observe. Same idiom as
        // ConsignmentReceiptServiceTests/HksAccountServiceTests.
        when(settlements.saveAndFlush(any())).thenAnswer(invocation -> {
            ProducerConsignmentSettlement settlement = invocation.getArgument(0);
            if (settlement.getSettlementNumber() == null) {
                ReflectionTestUtils.setField(settlement, "settlementNumber", "ICM-" + settlementNumberSequence.incrementAndGet());
            }
            return settlement;
        });
    }

    @Test void createDraftComputesGrossProceedsFromEligibleAllocations() {
        UUID allocationId = UUID.randomUUID();
        when(lines.findEligibleAllocationIds(organizationId, branchId, producerId, LocalDate.now()))
                .thenReturn(List.of(allocationId));
        SaleItemLotAllocation allocation = allocation(new BigDecimal("5.000"), new BigDecimal("40.0000"));
        when(allocationRepository.findAllByIdIn(List.of(allocationId))).thenReturn(List.of(allocation));
        ProducerSettlementLine mockLine = mock(ProducerSettlementLine.class);
        when(mockLine.isActive()).thenReturn(true);
        when(mockLine.getGrossProceedsAmount()).thenReturn(new BigDecimal("200.00"));
        when(mockLine.getSaleItemLotAllocation()).thenReturn(allocation);
        when(mockLine.getQuantity()).thenReturn(new BigDecimal("5.000"));
        when(mockLine.getUnitPrice()).thenReturn(new BigDecimal("40.0000"));
        when(lines.findAllBySettlement_IdOrderByCreatedAtAsc(any())).thenReturn(List.of(mockLine));

        ProducerSettlementResponse response = service.createDraft(branchId,
                new CreateProducerSettlementRequest(producerId, LocalDate.now(), new BigDecimal("10"), null, null));

        // basis = 5 * 40 = 200.00 ; commission = 10% of 200 = 20.00 ; net = 180.00
        assertThat(response.grossProceedsAmount()).isEqualByComparingTo("200.00");
        assertThat(response.commissionAmount()).isEqualByComparingTo("20.00");
        assertThat(response.netPayableAmount()).isEqualByComparingTo("180.00");
        assertThat(response.status()).isEqualTo(ProducerSettlementStatus.DRAFT);
        verifyNoInteractions(financialLedgerService);
    }

    @Test void createDraftRejectsWhenBranchDoesNotAllowCommissionAgentMode() {
        doThrow(new IllegalStateException("not allowed")).when(branch).requireAllowed(BusinessMode.COMMISSION_AGENT);
        when(lines.findEligibleAllocationIds(any(), any(), any(), any())).thenReturn(List.of());
        when(lines.findAllBySettlement_IdOrderByCreatedAtAsc(any())).thenReturn(List.of());

        assertThatThrownBy(() -> service.createDraft(branchId,
                new CreateProducerSettlementRequest(producerId, LocalDate.now(), new BigDecimal("10"), null, null)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test void confirmPostsAPositiveProducerSettlementMovementAndIsIdempotent() {
        ProducerConsignmentSettlement settlement = draftWithCalculation(new BigDecimal("1000.00"),
                new BigDecimal("100.00"), BigDecimal.ZERO);
        when(settlements.findForUpdate(settlement.getId(), organizationId)).thenReturn(Optional.of(settlement));
        when(lines.findAllBySettlement_IdOrderByCreatedAtAsc(settlement.getId())).thenReturn(List.of());
        stubEligibleSaleClaims(settlement.getId(), SaleStatus.COMPLETED);

        ProducerSettlementResponse response = service.confirm(settlement.getId());

        assertThat(response.status()).isEqualTo(ProducerSettlementStatus.CONFIRMED);
        verify(financialLedgerService).recordMovement(eq(organizationId), eq(FinancialPartyType.PRODUCER), eq(producerId),
                eq(FinancialMovementType.PRODUCER_SETTLEMENT), eq(new BigDecimal("900.00")), any(), eq("PRODUCER_SETTLEMENT"),
                eq(settlement.getId()), anyString());

        // Second call: already CONFIRMED - short-circuits, no second posting attempt.
        ProducerSettlementResponse second = service.confirm(settlement.getId());
        assertThat(second.status()).isEqualTo(ProducerSettlementStatus.CONFIRMED);
        verify(financialLedgerService, times(1)).recordMovement(any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test void confirmLocksSalesBeforeSettlementAndRejectsCancelledSaleWithoutPosting() {
        ProducerConsignmentSettlement settlement = draftWithCalculation(new BigDecimal("1000.00"),
                new BigDecimal("100.00"), BigDecimal.ZERO);
        UUID saleId = stubEligibleSaleClaims(settlement.getId(), SaleStatus.CANCELLED);
        when(settlements.findForUpdate(settlement.getId(), organizationId)).thenReturn(Optional.of(settlement));

        assertThatThrownBy(() -> service.confirm(settlement.getId()))
                .isInstanceOf(InvalidProducerSettlementStateException.class)
                .hasMessageContaining("no longer eligible");

        InOrder order = inOrder(saleRepository, settlements);
        order.verify(saleRepository).findAllByIdForUpdateOrderById(List.of(saleId));
        order.verify(settlements).findForUpdate(settlement.getId(), organizationId);
        verifyNoInteractions(financialLedgerService);
    }

    @Test void confirmRejectsClaimsChangedAfterSaleLocksWithoutPosting() {
        ProducerConsignmentSettlement settlement = draftWithCalculation(new BigDecimal("1000.00"),
                new BigDecimal("100.00"), BigDecimal.ZERO);
        UUID saleId = UUID.randomUUID();
        when(lines.findActiveSaleIdsBySettlementId(settlement.getId()))
                .thenReturn(List.of(saleId), List.of(UUID.randomUUID()));
        Sale sale = eligibleSale(saleId, SaleStatus.COMPLETED);
        when(saleRepository.findAllByIdForUpdateOrderById(List.of(saleId))).thenReturn(List.of(sale));
        when(settlements.findForUpdate(settlement.getId(), organizationId)).thenReturn(Optional.of(settlement));

        assertThatThrownBy(() -> service.confirm(settlement.getId()))
                .isInstanceOf(ProducerSettlementConflictException.class);
        verifyNoInteractions(financialLedgerService);
    }

    @Test void reverseDeactivatesLinesAndPostsReversal() {
        ProducerConsignmentSettlement settlement = draftWithCalculation(new BigDecimal("1000.00"),
                new BigDecimal("100.00"), BigDecimal.ZERO);
        when(settlements.findForUpdate(settlement.getId(), organizationId)).thenReturn(Optional.of(settlement));
        SaleItemLotAllocation allocation = allocation(new BigDecimal("5.000"), new BigDecimal("40.0000"));
        ProducerSettlementLine line = new ProducerSettlementLine(settlement, allocation, new BigDecimal("40.0000"));
        when(lines.findAllBySettlement_IdOrderByCreatedAtAsc(settlement.getId())).thenReturn(List.of(line));
        settlement.confirm(actor, java.time.Instant.now());

        ProducerSettlementResponse response = service.reverse(settlement.getId(), new ReverseProducerSettlementRequest("mistake"));

        assertThat(response.status()).isEqualTo(ProducerSettlementStatus.REVERSED);
        assertThat(line.isActive()).isFalse();
        verify(financialLedgerService).reverseMovement(eq(organizationId), eq(FinancialPartyType.PRODUCER), eq(producerId),
                eq(FinancialMovementType.PRODUCER_SETTLEMENT), eq(FinancialMovementType.PRODUCER_SETTLEMENT_REVERSAL),
                eq("PRODUCER_SETTLEMENT"), eq(settlement.getId()), any(), anyString());
    }

    @Test void flagForCancelledAllocationsRecalculatesDraftAndFlagsConfirmedSettlements() {
        ProducerConsignmentSettlement draft = draftWithCalculation(new BigDecimal("100.00"), BigDecimal.ZERO, BigDecimal.ZERO);
        ProducerConsignmentSettlement confirmed = draftWithCalculation(new BigDecimal("1000.00"), new BigDecimal("100.00"), BigDecimal.ZERO);
        confirmed.confirm(actor, java.time.Instant.now());

        SaleItemLotAllocation allocation = allocation(new BigDecimal("5.000"), new BigDecimal("40.0000"));
        UUID allocationId = UUID.randomUUID();
        when(allocation.getId()).thenReturn(allocationId);
        ProducerSettlementLine draftLine = new ProducerSettlementLine(draft, allocation, new BigDecimal("40.0000"));
        ProducerSettlementLine confirmedLine = new ProducerSettlementLine(confirmed, allocation, new BigDecimal("40.0000"));
        when(lines.findAllBySaleItemLotAllocation_IdInAndActiveTrue(Set.of(allocationId)))
                .thenReturn(List.of(draftLine, confirmedLine));
        when(settlements.findForUpdate(draft.getId(), organizationId)).thenReturn(Optional.of(draft));
        when(settlements.findForUpdate(confirmed.getId(), organizationId)).thenReturn(Optional.of(confirmed));

        service.flagForCancelledAllocations(Set.of(allocationId), "sale cancelled");

        assertThat(draft.getStatus()).isEqualTo(ProducerSettlementStatus.DRAFT);
        assertThat(draft.getGrossProceedsAmount()).isEqualByComparingTo("0.00");
        assertThat(confirmed.getStatus()).isEqualTo(ProducerSettlementStatus.NEEDS_REVIEW);
        InOrder order = inOrder(settlements);
        for (UUID settlementId : java.util.stream.Stream.of(draft.getId(), confirmed.getId()).sorted().toList()) {
            order.verify(settlements).findForUpdate(settlementId, organizationId);
        }
    }

    @Test void reviewedSettlementCanBeCompensatedOnceWithoutLosingReviewEvidence() {
        ProducerConsignmentSettlement settlement = draftWithCalculation(new BigDecimal("1000.00"),
                new BigDecimal("100.00"), BigDecimal.ZERO);
        settlement.confirm(actor, java.time.Instant.now());
        settlement.flagNeedsReview("sale cancelled", java.time.Instant.now());
        when(settlements.findForUpdate(settlement.getId(), organizationId)).thenReturn(Optional.of(settlement));
        when(lines.findAllBySettlement_IdOrderByCreatedAtAsc(settlement.getId())).thenReturn(List.of());

        ProducerSettlementResponse first = service.reverse(settlement.getId(), new ReverseProducerSettlementRequest("compensate"));
        ProducerSettlementResponse second = service.reverse(settlement.getId(), new ReverseProducerSettlementRequest("again"));

        assertThat(first.status()).isEqualTo(ProducerSettlementStatus.REVERSED);
        assertThat(second.reviewReason()).isEqualTo("sale cancelled");
        verify(financialLedgerService, times(1)).reverseMovement(any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test void compensationFailureDoesNotEmitACompletedReversalAudit() {
        ProducerConsignmentSettlement settlement = draftWithCalculation(new BigDecimal("1000.00"),
                new BigDecimal("100.00"), BigDecimal.ZERO);
        settlement.confirm(actor, java.time.Instant.now());
        settlement.flagNeedsReview("sale cancelled", java.time.Instant.now());
        when(settlements.findForUpdate(settlement.getId(), organizationId)).thenReturn(Optional.of(settlement));
        when(lines.findAllBySettlement_IdOrderByCreatedAtAsc(settlement.getId())).thenReturn(List.of());
        doThrow(new org.springframework.dao.DataIntegrityViolationException("injected compensation failure"))
                .when(financialLedgerService).reverseMovement(any(), any(), any(), any(), any(), any(), any(), any(), any());

        assertThatThrownBy(() -> service.reverse(settlement.getId(), new ReverseProducerSettlementRequest("compensate")))
                .isInstanceOf(ProducerSettlementConflictException.class);
        verify(auditService, never()).record(any(), any(), any(), any(), eq(AuditAction.REVERSE), any());
    }

    @Test void recalculateAuditFailureIsNotSwallowed() {
        ProducerConsignmentSettlement settlement = draftWithCalculation(new BigDecimal("100.00"), BigDecimal.ZERO, BigDecimal.ZERO);
        when(settlements.findForUpdate(settlement.getId(), organizationId)).thenReturn(Optional.of(settlement));
        when(lines.findEligibleAllocationIds(any(), any(), any(), any())).thenReturn(List.of());
        when(lines.findAllBySettlement_IdOrderByCreatedAtAsc(settlement.getId())).thenReturn(List.of());
        doThrow(new IllegalStateException("audit unavailable")).when(auditService)
                .record(any(), any(), any(), any(), any(), any());

        assertThatThrownBy(() -> service.recalculate(settlement.getId()))
                .isInstanceOf(IllegalStateException.class).hasMessage("audit unavailable");
    }

    @Test void flagForCancelledAllocationsIsANoOpForAnEmptySet() {
        service.flagForCancelledAllocations(Set.of(), "unused");
        verifyNoInteractions(settlements);
    }

    private ProducerConsignmentSettlement draftWithCalculation(BigDecimal gross, BigDecimal commission, BigDecimal deductionsTotal) {
        ProducerConsignmentSettlement settlement = new ProducerConsignmentSettlement(organization, company, branch, producer,
                LocalDate.now(), new BigDecimal("10"), null, null, actor);
        ReflectionTestUtils.setField(settlement, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(settlement, "settlementNumber", "ICM-TEST-" + settlementNumberSequence.incrementAndGet());
        settlement.applyCalculation(gross, commission, deductionsTotal);
        return settlement;
    }

    private SaleItemLotAllocation allocation(BigDecimal quantity, BigDecimal unitPrice) {
        Sale sale = mock(Sale.class);
        when(sale.getOrganization()).thenReturn(organization);
        Product product = mock(Product.class);
        SaleItem saleItem = mock(SaleItem.class);
        when(saleItem.getSale()).thenReturn(sale);
        when(saleItem.getUnitPrice()).thenReturn(unitPrice);
        when(saleItem.getProduct()).thenReturn(product);
        Lot lot = mock(Lot.class);
        when(lot.getProducer()).thenReturn(producer);
        SaleItemLotAllocation allocation = mock(SaleItemLotAllocation.class);
        when(allocation.getSaleItem()).thenReturn(saleItem);
        when(allocation.getQuantity()).thenReturn(quantity);
        when(allocation.getLot()).thenReturn(lot);
        return allocation;
    }

    private UUID stubEligibleSaleClaims(UUID settlementId, SaleStatus status) {
        UUID saleId = UUID.randomUUID();
        when(lines.findActiveSaleIdsBySettlementId(settlementId)).thenReturn(List.of(saleId));
        Sale sale = eligibleSale(saleId, status);
        when(saleRepository.findAllByIdForUpdateOrderById(List.of(saleId)))
                .thenReturn(List.of(sale));
        return saleId;
    }

    private Sale eligibleSale(UUID saleId, SaleStatus status) {
        Sale sale = mock(Sale.class);
        when(sale.getId()).thenReturn(saleId);
        when(sale.getOrganization()).thenReturn(organization);
        when(sale.getBranch()).thenReturn(branch);
        when(sale.getStatus()).thenReturn(status);
        return sale;
    }
}
