package com.halerp.backend.consignment.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.consignment.api.dto.*;
import com.halerp.backend.consignment.domain.*;
import com.halerp.backend.consignment.persistence.*;
import com.halerp.backend.inventory.domain.*;
import com.halerp.backend.inventory.persistence.*;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.producer.domain.Producer;
import com.halerp.backend.producer.persistence.ProducerRepository;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.product.persistence.ProductRepository;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.shared.security.*;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ConsignmentReceiptServiceTests {
    private final ConsignmentReceiptRepository receipts = mock(ConsignmentReceiptRepository.class);
    private final ConsignmentReceiptItemRepository items = mock(ConsignmentReceiptItemRepository.class);
    private final BranchRepository branches = mock(BranchRepository.class);
    private final ProducerRepository producers = mock(ProducerRepository.class);
    private final ProductRepository products = mock(ProductRepository.class);
    private final LotRepository lots = mock(LotRepository.class);
    private final InventoryMovementRepository movements = mock(InventoryMovementRepository.class);
    private final AuditService audit = mock(AuditService.class);
    private final CurrentUser current = mock(CurrentUser.class);
    private final AccessControlService access = mock(AccessControlService.class);
    private final EntityManager entityManager = mock(EntityManager.class);
    private final ConsignmentReceiptService service = new ConsignmentReceiptService(receipts, items, branches,
            producers, products, lots, movements, audit, current, access, entityManager);

    @Test void createsDraftWithoutPurchaseCostOrFinancialCollaborator() {
        Fixture f = base();
        when(branches.findByIdForUpdate(f.branchId())).thenReturn(Optional.of(f.branch()));
        when(producers.findById(f.producerId())).thenReturn(Optional.of(f.producer()));
        when(products.findAllById(any())).thenReturn(List.of(f.product()));
        when(receipts.saveAndFlush(any())).thenAnswer(invocation -> {
            ConsignmentReceipt receipt = invocation.getArgument(0);
            org.springframework.test.util.ReflectionTestUtils.setField(receipt, "id", f.receiptId());
            org.springframework.test.util.ReflectionTestUtils.setField(receipt, "receiptNumber", "EMK-000001");
            return receipt;
        });
        var request = request(f.producerId(), f.productId(), "12.000");
        var response = service.create(f.branchId(), request);
        assertThat(response.status()).isEqualTo(ConsignmentReceiptStatus.DRAFT);
        assertThat(response.receiptNumber()).isEqualTo("EMK-000001");
        assertThat(response.items()).singleElement().satisfies(item -> {
            assertThat(item.quantity()).isEqualByComparingTo("12.000");
            assertThat(item).extracting(ConsignmentReceiptItemResponse::productId).isEqualTo(f.productId());
        });
        assertThat(ConsignmentReceiptItem.class.getDeclaredFields())
                .extracting(java.lang.reflect.Field::getName).doesNotContain("unitCost", "purchaseCost");
        assertThat(Arrays.stream(ConsignmentReceiptService.class.getDeclaredFields()).map(java.lang.reflect.Field::getType))
                .noneMatch(type -> type.getName().contains("Financial"));
        verify(f.branch()).requireAllowed(BusinessMode.COMMISSION_AGENT);
        verifyNoInteractions(lots, movements);
    }

    @Test void completionCreatesConsignmentLotsAndInventoryButNoFinancialPath() {
        CompletionFixture f = completionFixture();
        when(lots.saveAllAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        var response = service.complete(f.receiptId());
        assertThat(response.status()).isEqualTo(ConsignmentReceiptStatus.COMPLETED);
        ArgumentCaptor<Iterable<Lot>> lotCaptor = iterableLotCaptor();
        verify(lots).saveAllAndFlush(lotCaptor.capture());
        assertThat(lotCaptor.getValue()).singleElement().satisfies(lot -> {
            assertThat(lot.getOriginType()).isEqualTo(LotOriginType.CONSIGNMENT_RECEIPT);
            assertThat(lot.getAcquisitionType()).isEqualTo(LotAcquisitionType.CONSIGNMENT);
            assertThat(lot.getReceivedQuantity()).isEqualByComparingTo("10.000");
        });
        ArgumentCaptor<Iterable<InventoryMovement>> movementCaptor = iterableMovementCaptor();
        verify(movements).saveAll(movementCaptor.capture());
        assertThat(movementCaptor.getValue()).singleElement().satisfies(movement -> {
            assertThat(movement.getMovementType()).isEqualTo(InventoryMovementType.CONSIGNMENT_RECEIPT);
            assertThat(movement.getQuantity()).isEqualByComparingTo("10.000");
            assertThat(movement.getReferenceType()).isEqualTo("CONSIGNMENT_RECEIPT_ITEM");
        });
        verify(f.receipt()).complete(eq(f.actor()), any(Instant.class));
        verify(audit).record(eq(f.organizationId()), eq(f.branchId()),
                eq(AuditEntityType.CONSIGNMENT_RECEIPT), eq(f.receiptId()), eq(AuditAction.COMPLETE), anyMap());
    }

    @Test void reversalUsesAppendOnlyMovementAndRejectsAnyConsumedStock() {
        CompletionFixture f = completedForReversal(false);
        var response = service.reverse(f.receiptId(), new ReverseConsignmentReceiptRequest("Physical return"));
        assertThat(response.status()).isEqualTo(ConsignmentReceiptStatus.REVERSED);
        ArgumentCaptor<Iterable<InventoryMovement>> movementCaptor = iterableMovementCaptor();
        verify(movements).saveAllAndFlush(movementCaptor.capture());
        assertThat(movementCaptor.getValue()).singleElement().satisfies(movement -> {
            assertThat(movement.getMovementType()).isEqualTo(InventoryMovementType.CONSIGNMENT_RECEIPT_REVERSAL);
            assertThat(movement.getQuantity()).isEqualByComparingTo("-10.000");
            assertThat(movement.getReferenceType()).isEqualTo("INVENTORY_MOVEMENT");
        });
        verify(f.lot()).deactivate();
        verify(f.receipt()).reverse(eq(f.actor()), any(Instant.class), eq("Physical return"));

        reset(receipts, items, branches, lots, movements, audit, current, access, entityManager);
        CompletionFixture consumed = completedForReversal(true);
        assertThatThrownBy(() -> service.reverse(consumed.receiptId(),
                new ReverseConsignmentReceiptRequest("Return")))
                .isInstanceOf(ConsignmentReceiptConflictException.class);
        verify(movements, never()).saveAllAndFlush(any());
        verify(consumed.lot(), never()).deactivate();
        verify(consumed.receipt(), never()).reverse(any(), any(), anyString());
    }

    @Test void foreignTenantIdentifierUsesScopedLookupAndReturnsNotFound() {
        UUID id = UUID.randomUUID(), organizationId = UUID.randomUUID();
        when(current.organizationId()).thenReturn(organizationId);
        assertThatThrownBy(() -> service.findById(id)).isInstanceOf(ConsignmentReceiptNotFoundException.class);
        verify(receipts).findByIdAndOrganizationId(id, organizationId);
        verify(receipts, never()).findById(id);
    }

    private CompletionFixture completedForReversal(boolean consumed) {
        CompletionFixture f = completionFixture();
        reset(receipts, items, branches, lots, movements, audit, current, access, entityManager);
        stubIdentity(f);
        when(f.receipt().getStatus()).thenReturn(ConsignmentReceiptStatus.COMPLETED, ConsignmentReceiptStatus.REVERSED);
        when(receipts.findByIdForUpdate(f.receiptId(), f.organizationId())).thenReturn(Optional.of(f.receipt()));
        when(items.findAllByReceiptIdOrderById(f.receiptId())).thenReturn(List.of(f.item()));
        when(lots.findAllByConsignmentReceiptIdForReversal(f.receiptId())).thenReturn(List.of(f.lot()));
        when(movements.existsByLotIdInAndMovementTypeNot(List.of(f.lotId()),
                InventoryMovementType.CONSIGNMENT_RECEIPT)).thenReturn(consumed);
        LotRemainingProjection balance = mock(LotRemainingProjection.class);
        when(balance.getLotId()).thenReturn(f.lotId()); when(balance.getRemainingQuantity()).thenReturn(new BigDecimal("10.000"));
        when(movements.summarizeRemainingByLotIds(List.of(f.lotId()))).thenReturn(List.of(balance));
        InventoryMovement original = mock(InventoryMovement.class); UUID movementId = UUID.randomUUID();
        when(original.getId()).thenReturn(movementId); when(original.getLot()).thenReturn(f.lot());
        when(original.getQuantity()).thenReturn(new BigDecimal("10.000")); when(original.getReferenceId()).thenReturn(f.itemId());
        when(movements.findAllByMovementTypeAndReferenceTypeAndReferenceIdIn(
                InventoryMovementType.CONSIGNMENT_RECEIPT, "CONSIGNMENT_RECEIPT_ITEM", Set.of(f.itemId())))
                .thenReturn(List.of(original));
        return f;
    }

    private CompletionFixture completionFixture() {
        Fixture base = base();
        ConsignmentReceipt receipt = mock(ConsignmentReceipt.class);
        ConsignmentReceiptItem item = mock(ConsignmentReceiptItem.class);
        Lot lot = mock(Lot.class); UUID itemId = UUID.randomUUID(), lotId = UUID.randomUUID();
        CompletionFixture f = new CompletionFixture(base, receipt, item, lot, itemId, lotId);
        stubIdentity(f);
        when(receipt.getStatus()).thenReturn(ConsignmentReceiptStatus.DRAFT, ConsignmentReceiptStatus.COMPLETED);
        when(receipts.findByIdForUpdate(f.receiptId(), f.organizationId())).thenReturn(Optional.of(receipt));
        when(branches.findByIdForUpdate(f.branchId())).thenReturn(Optional.of(f.branch()));
        when(producers.findById(f.producerId())).thenReturn(Optional.of(f.producer()));
        when(items.findAllByReceiptIdOrderById(f.receiptId())).thenReturn(List.of(item));
        return f;
    }

    private void stubIdentity(CompletionFixture f) {
        when(current.organizationId()).thenReturn(f.organizationId()); when(current.userId()).thenReturn(f.actorId());
        when(access.branch(f.branchId())).thenReturn(true); when(entityManager.getReference(AppUser.class, f.actorId())).thenReturn(f.actor());
        when(f.receipt().getId()).thenReturn(f.receiptId()); when(f.receipt().getOrganization()).thenReturn(f.organization());
        when(f.receipt().getCompany()).thenReturn(f.company()); when(f.receipt().getBranch()).thenReturn(f.branch());
        when(f.receipt().getProducer()).thenReturn(f.producer()); when(f.receipt().getReceiptNumber()).thenReturn("EMK-000001");
        when(f.receipt().getReceiptDate()).thenReturn(LocalDate.now()); when(f.receipt().getCreatedBy()).thenReturn(f.actor());
        when(f.receipt().getCompletedBy()).thenReturn(f.actor()); when(f.receipt().getReversedBy()).thenReturn(f.actor());
        when(f.actor().getId()).thenReturn(f.actorId());
        when(f.item().getId()).thenReturn(f.itemId()); when(f.item().getProduct()).thenReturn(f.product());
        when(f.item().getQuantity()).thenReturn(new BigDecimal("10.000")); when(f.item().getUnit()).thenReturn(UnitOfMeasure.KG);
        when(f.lot().getId()).thenReturn(f.lotId()); when(f.lot().isActive()).thenReturn(true);
        when(f.lot().getReceivedQuantity()).thenReturn(new BigDecimal("10.000")); when(f.lot().getUnit()).thenReturn(UnitOfMeasure.KG);
        when(f.lot().getOrganization()).thenReturn(f.organization()); when(f.lot().getCompany()).thenReturn(f.company());
        when(f.lot().getBranch()).thenReturn(f.branch()); when(f.lot().getProduct()).thenReturn(f.product());
        when(f.lot().getConsignmentReceiptItem()).thenReturn(f.item());
    }

    private Fixture base() {
        UUID organizationId = UUID.randomUUID(), companyId = UUID.randomUUID(), branchId = UUID.randomUUID();
        UUID producerId = UUID.randomUUID(), productId = UUID.randomUUID(), receiptId = UUID.randomUUID(), actorId = UUID.randomUUID();
        Organization organization = mock(Organization.class); Company company = mock(Company.class);
        Branch branch = mock(Branch.class); Producer producer = mock(Producer.class); Product product = mock(Product.class);
        AppUser actor = mock(AppUser.class);
        when(organization.getId()).thenReturn(organizationId); when(organization.isActive()).thenReturn(true);
        when(company.getId()).thenReturn(companyId); when(company.getOrganization()).thenReturn(organization); when(company.isActive()).thenReturn(true);
        when(branch.getId()).thenReturn(branchId); when(branch.getCompany()).thenReturn(company); when(branch.isActive()).thenReturn(true);
        when(producer.getId()).thenReturn(producerId); when(producer.getOrganization()).thenReturn(organization); when(producer.isActive()).thenReturn(true);
        when(product.getId()).thenReturn(productId); when(product.getOrganization()).thenReturn(organization);
        when(product.getDefaultUnit()).thenReturn(UnitOfMeasure.KG); when(product.isActive()).thenReturn(true);
        when(actor.getId()).thenReturn(actorId); when(current.organizationId()).thenReturn(organizationId);
        when(current.userId()).thenReturn(actorId); when(current.organization()).thenReturn(organization);
        when(access.branch(branchId)).thenReturn(true); when(entityManager.getReference(AppUser.class, actorId)).thenReturn(actor);
        return new Fixture(receiptId, organizationId, companyId, branchId, producerId, productId, actorId,
                organization, company, branch, producer, product, actor);
    }

    private static ConsignmentReceiptRequest request(UUID producerId, UUID productId, String quantity) {
        return new ConsignmentReceiptRequest(producerId, LocalDate.now(), "Entrusted",
                List.of(new ConsignmentReceiptItemRequest(productId, new BigDecimal(quantity), UnitOfMeasure.KG,
                        null, null, null, null, "Item")));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static ArgumentCaptor<Iterable<Lot>> iterableLotCaptor() { return (ArgumentCaptor) ArgumentCaptor.forClass(Iterable.class); }
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static ArgumentCaptor<Iterable<InventoryMovement>> iterableMovementCaptor() { return (ArgumentCaptor) ArgumentCaptor.forClass(Iterable.class); }

    private record Fixture(UUID receiptId, UUID organizationId, UUID companyId, UUID branchId,
            UUID producerId, UUID productId, UUID actorId, Organization organization, Company company,
            Branch branch, Producer producer, Product product, AppUser actor) {}
    private record CompletionFixture(Fixture base, ConsignmentReceipt receipt, ConsignmentReceiptItem item,
            Lot lot, UUID itemId, UUID lotId) {
        UUID receiptId() { return base.receiptId(); } UUID organizationId() { return base.organizationId(); }
        UUID branchId() { return base.branchId(); } UUID producerId() { return base.producerId(); }
        UUID actorId() { return base.actorId(); } Organization organization() { return base.organization(); }
        Company company() { return base.company(); } Branch branch() { return base.branch(); }
        Producer producer() { return base.producer(); } Product product() { return base.product(); }
        AppUser actor() { return base.actor(); }
    }
}
