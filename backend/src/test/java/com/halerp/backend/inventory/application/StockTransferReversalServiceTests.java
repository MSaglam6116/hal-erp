package com.halerp.backend.inventory.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.inventory.api.dto.*;
import com.halerp.backend.inventory.domain.*;
import com.halerp.backend.inventory.persistence.*;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.product.persistence.ProductRepository;
import com.halerp.backend.receiving.domain.*;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.shared.security.*;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class StockTransferReversalServiceTests {
    private final StockTransferRepository transfers=mock(StockTransferRepository.class); private final StockTransferItemRepository items=mock(StockTransferItemRepository.class); private final StockTransferAllocationRepository allocations=mock(StockTransferAllocationRepository.class); private final BranchRepository branches=mock(BranchRepository.class); private final ProductRepository products=mock(ProductRepository.class); private final LotRepository lots=mock(LotRepository.class); private final LotNumberRepository numbers=mock(LotNumberRepository.class); private final InventoryMovementRepository movements=mock(InventoryMovementRepository.class); private final CurrentUser current=mock(CurrentUser.class); private final AccessControlService access=mock(AccessControlService.class); private final AuditService audit=mock(AuditService.class); private final EntityManager em=mock(EntityManager.class);
    private final StockTransferService service=new StockTransferService(transfers,items,allocations,branches,products,lots,numbers,movements,current,access,audit,em);
    private Organization org; private Company company; private Branch sourceBranch,destinationBranch; private Product product; private AppUser actor; private StockTransfer transfer; private StockTransferItem item; private Lot source,destination; private StockTransferAllocation allocation;

    @BeforeEach void setup(){org=mock(Organization.class);company=mock(Company.class);sourceBranch=branch("TRB");destinationBranch=branch("RZE");product=mock(Product.class);actor=mock(AppUser.class);UUID orgId=UUID.randomUUID();when(org.getId()).thenReturn(orgId);when(org.isActive()).thenReturn(true);when(company.getOrganization()).thenReturn(org);when(company.isActive()).thenReturn(true);when(product.getId()).thenReturn(UUID.randomUUID());when(product.getCode()).thenReturn("DOMATES");when(product.getName()).thenReturn("Domates");when(actor.getId()).thenReturn(UUID.randomUUID());when(actor.getUsername()).thenReturn("ADMIN");when(current.organizationId()).thenReturn(orgId);when(access.branch(any())).thenReturn(true);transfer=id(new StockTransfer(org,sourceBranch,destinationBranch,"P1-TRF-001",LocalDate.now(),null,actor));transfer.complete();item=id(new StockTransferItem(transfer,product,new BigDecimal("10.000"),UnitOfMeasure.KG,null));source=receiptLot();destination=id(new Lot(transfer,item,source,new BigDecimal("10.000"),"TRF-LOT",Instant.now()));allocation=id(new StockTransferAllocation(item,source,destination,new BigDecimal("10.000")));when(transfers.findByIdForUpdate(transfer.getId())).thenReturn(Optional.of(transfer));when(transfers.saveAndFlush(any())).thenAnswer(i->i.getArgument(0));when(items.findAllByTransferIdOrderByCreatedAtAscIdAsc(transfer.getId())).thenReturn(List.of(item));when(allocations.findAllByItemTransferIdOrderByCreatedAtAscIdAsc(transfer.getId())).thenReturn(List.of(allocation));when(lots.findAllByIdForAdjustmentReversal(any())).thenReturn(List.of(source,destination));InventoryMovement incoming=original(destination,InventoryMovementType.STOCK_TRANSFER_IN,"10.000");InventoryMovement outgoing=original(source,InventoryMovementType.STOCK_TRANSFER_OUT,"-10.000");when(movements.findAllByMovementTypeAndReferenceTypeAndReferenceIdIn(eq(InventoryMovementType.STOCK_TRANSFER_IN),any(),any())).thenReturn(List.of(incoming));when(movements.findAllByMovementTypeAndReferenceTypeAndReferenceIdIn(eq(InventoryMovementType.STOCK_TRANSFER_OUT),any(),any())).thenReturn(List.of(outgoing));when(movements.countByLotIdIn(Set.of(destination.getId()))).thenReturn(1L);LotRemainingProjection balance=mock(LotRemainingProjection.class);when(balance.getRemainingQuantity()).thenReturn(new BigDecimal("10.000"));when(movements.summarizeRemainingByLotIds(Set.of(destination.getId()))).thenReturn(List.of(balance));}

    @Test void untouchedTransferReversesWithExactCompensationAndAudit(){UUID orgId=org.getId(),branchId=sourceBranch.getId(),transferId=transfer.getId();service.reverse(transferId);assertThat(transfer.getStatus()).isEqualTo(StockTransferStatus.REVERSED);assertThat(destination.isActive()).isFalse();var captor=ArgumentCaptor.forClass(InventoryMovement.class);verify(movements,times(2)).save(captor.capture());assertThat(captor.getAllValues()).extracting(InventoryMovement::getMovementType).containsExactly(InventoryMovementType.STOCK_TRANSFER_IN_REVERSAL,InventoryMovementType.STOCK_TRANSFER_OUT_REVERSAL);assertThat(captor.getAllValues()).extracting(InventoryMovement::getQuantity).containsExactly(new BigDecimal("-10.000"),new BigDecimal("10.000"));verify(audit).record(eq(orgId),eq(branchId),eq(AuditEntityType.STOCK_TRANSFER),eq(transferId),eq(AuditAction.REVERSE),anyMap());}
    @Test void downstreamDestinationHistoryRejectsAtomically(){when(movements.countByLotIdIn(any())).thenReturn(2L);assertThatThrownBy(()->service.reverse(transfer.getId())).isInstanceOf(StockTransferConflictException.class).hasMessageContaining("daha sonra çıkış");assertThat(transfer.getStatus()).isEqualTo(StockTransferStatus.COMPLETED);verify(movements,never()).save(any());verifyNoInteractions(audit);}
    @Test void secondReversalRejectsBeforeLedgerWrites(){transfer.reverse();assertThatThrownBy(()->service.reverse(transfer.getId())).isInstanceOf(StockTransferConflictException.class).hasMessageContaining("daha önce");verify(movements,never()).save(any());verifyNoInteractions(audit);}
    @Test void invalidOriginalMovementQuantityRejects(){InventoryMovement invalid=original(destination,InventoryMovementType.STOCK_TRANSFER_IN,"9.000");when(movements.findAllByMovementTypeAndReferenceTypeAndReferenceIdIn(eq(InventoryMovementType.STOCK_TRANSFER_IN),any(),any())).thenReturn(List.of(invalid));assertThatThrownBy(()->service.reverse(transfer.getId())).isInstanceOf(StockTransferConflictException.class).hasMessageContaining("tutarsız");verify(movements,never()).save(any());verifyNoInteractions(audit);}
    @Test void updateRejectsInaccessibleExistingScopeBeforeRequestedBranchesOrItemsAreTouched(){
        StockTransfer draft=id(new StockTransfer(org,sourceBranch,destinationBranch,"P30-OLD",LocalDate.now(),"old",actor));
        when(transfers.findByIdForUpdate(draft.getId())).thenReturn(Optional.of(draft));
        when(access.branch(sourceBranch.getId())).thenReturn(false);
        UUID requestedSource=UUID.randomUUID(),requestedDestination=UUID.randomUUID();
        var request=new StockTransferRequest(requestedSource,requestedDestination,"P30-NEW",LocalDate.now().plusDays(1),"new",
                List.of(new StockTransferItemRequest(product.getId(),new BigDecimal("2.000"),UnitOfMeasure.KG,null)));

        assertThatThrownBy(()->service.update(draft.getId(),request)).isInstanceOf(org.springframework.security.access.AccessDeniedException.class);

        assertThat(draft.getTransferNumber()).isEqualTo("P30-OLD");
        assertThat(draft.getSourceBranch()).isSameAs(sourceBranch);
        assertThat(draft.getDestinationBranch()).isSameAs(destinationBranch);
        verifyNoInteractions(branches);
        verify(items,never()).deleteAllByTransferId(any());
        verify(items,never()).saveAllAndFlush(any());
        verify(movements,never()).save(any());
        verifyNoInteractions(audit);
    }
    @Test void updateSucceedsOnlyAfterExistingAndRequestedScopesAreAuthorized(){
        StockTransfer draft=id(new StockTransfer(org,sourceBranch,destinationBranch,"P30-OLD-OK",LocalDate.now(),null,actor));
        Branch requestedSource=branch("NEW-S"),requestedDestination=branch("NEW-D");
        when(transfers.findByIdForUpdate(draft.getId())).thenReturn(Optional.of(draft));
        when(branches.findByIdForUpdate(requestedSource.getId())).thenReturn(Optional.of(requestedSource));
        when(branches.findByIdForUpdate(requestedDestination.getId())).thenReturn(Optional.of(requestedDestination));
        when(transfers.existsByOrganizationIdAndTransferNumberAndIdNot(org.getId(),"P30-NEW-OK",draft.getId())).thenReturn(false);
        when(product.getOrganization()).thenReturn(org);when(product.isActive()).thenReturn(true);when(product.getDefaultUnit()).thenReturn(UnitOfMeasure.KG);
        when(products.findById(product.getId())).thenReturn(Optional.of(product));
        when(items.saveAllAndFlush(any())).thenAnswer(invocation->invocation.getArgument(0));
        var request=new StockTransferRequest(requestedSource.getId(),requestedDestination.getId(),"P30-NEW-OK",LocalDate.now(),null,
                List.of(new StockTransferItemRequest(product.getId(),new BigDecimal("2.000"),UnitOfMeasure.KG,null)));

        service.update(draft.getId(),request);

        assertThat(draft.getSourceBranch()).isSameAs(requestedSource);
        assertThat(draft.getDestinationBranch()).isSameAs(requestedDestination);
        assertThat(draft.getTransferNumber()).isEqualTo("P30-NEW-OK");
        verify(access).branch(sourceBranch.getId());verify(access).branch(destinationBranch.getId());
        verify(access).branch(requestedSource.getId());verify(access).branch(requestedDestination.getId());
        verify(items).deleteAllByTransferId(draft.getId());verify(items).saveAllAndFlush(any());
        UUID organizationId=org.getId(),requestedSourceId=requestedSource.getId();
        verify(audit).record(eq(organizationId),eq(requestedSourceId),eq(AuditEntityType.STOCK_TRANSFER),
                eq(draft.getId()),eq(AuditAction.UPDATE),anyMap());
        verify(movements,never()).save(any());
    }

    private Branch branch(String code){Branch b=mock(Branch.class);when(b.getId()).thenReturn(UUID.randomUUID());when(b.getCode()).thenReturn(code);when(b.getName()).thenReturn(code);when(b.getCompany()).thenReturn(company);when(b.isActive()).thenReturn(true);return b;}
    private Lot receiptLot(){Lot l=mock(Lot.class);GoodsReceipt r=mock(GoodsReceipt.class);when(l.getId()).thenReturn(UUID.randomUUID());when(l.getLotNumber()).thenReturn("SRC");when(l.getOrganization()).thenReturn(org);when(l.getCompany()).thenReturn(company);when(l.getBranch()).thenReturn(sourceBranch);when(l.getProduct()).thenReturn(product);when(l.getUnit()).thenReturn(UnitOfMeasure.KG);when(l.getOriginType()).thenReturn(LotOriginType.GOODS_RECEIPT);when(l.getGoodsReceipt()).thenReturn(r);when(l.isActive()).thenReturn(true);when(r.getStatus()).thenReturn(GoodsReceiptStatus.COMPLETED);return l;}
    private InventoryMovement original(Lot lot,InventoryMovementType type,String quantity){InventoryMovement m=mock(InventoryMovement.class);when(m.getReferenceId()).thenReturn(allocation.getId());when(m.getLot()).thenReturn(lot);when(m.getMovementType()).thenReturn(type);when(m.getQuantity()).thenReturn(new BigDecimal(quantity));return m;}
    private static <T>T id(T value){ReflectionTestUtils.setField(value,"id",UUID.randomUUID());return value;}
}
