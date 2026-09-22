package com.halerp.backend.hks.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.consignment.api.dto.ConsignmentReceiptResponse;
import com.halerp.backend.consignment.application.ConsignmentReceiptService;
import com.halerp.backend.hks.api.dto.ConvertInboundShipmentRequest;
import com.halerp.backend.hks.domain.*;
import com.halerp.backend.hks.persistence.*;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.producer.domain.Producer;
import com.halerp.backend.producer.persistence.ProducerRepository;
import com.halerp.backend.product.domain.Product;
import com.halerp.backend.product.persistence.ProductRepository;
import com.halerp.backend.receiving.api.dto.GoodsReceiptResponse;
import com.halerp.backend.receiving.application.GoodsReceiptService;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.shared.security.*;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class InboundShipmentConversionTests {
    private final InboundShipmentDraftRepository drafts = mock(InboundShipmentDraftRepository.class);
    private final InboundShipmentLineRepository lines = mock(InboundShipmentLineRepository.class);
    private final InboundShipmentSourceRepository sources = mock(InboundShipmentSourceRepository.class);
    private final HksIncomingObservationRepository observations = mock(HksIncomingObservationRepository.class);
    private final HksAccountRepository accounts = mock(HksAccountRepository.class);
    private final HksWorkplaceMappingRepository workplaces = mock(HksWorkplaceMappingRepository.class);
    private final HksProductMappingRepository productMappings = mock(HksProductMappingRepository.class);
    private final BranchRepository branches = mock(BranchRepository.class);
    private final ProducerRepository producers = mock(ProducerRepository.class);
    private final ProductRepository products = mock(ProductRepository.class);
    private final GoodsReceiptService goodsReceipts = mock(GoodsReceiptService.class);
    private final ConsignmentReceiptService consignmentReceipts = mock(ConsignmentReceiptService.class);
    private final CurrentUser current = mock(CurrentUser.class);
    private final AccessControlService access = mock(AccessControlService.class);
    private final EntityManager entityManager = mock(EntityManager.class);
    private final AuditService audit = mock(AuditService.class);
    private final InboundShipmentWorkflowService service = new InboundShipmentWorkflowService(drafts, lines,
            sources, observations, accounts, workplaces, productMappings, branches, producers, products,
            goodsReceipts, consignmentReceipts, current, access, entityManager, audit);
    private Fixture fixture;

    @BeforeEach
    void setUp() { fixture = fixture(); }

    @Test
    void purchaseConversionCreatesExactlyOneDraftWithoutFabricatedCostOrSideEffects() {
        UUID receiptId = UUID.randomUUID();
        GoodsReceiptResponse receipt = mock(GoodsReceiptResponse.class);
        when(receipt.id()).thenReturn(receiptId);
        when(goodsReceipts.createFromInboundDraft(eq(fixture.branchId), any(), eq(fixture.draftId))).thenReturn(receipt);

        var result = service.convert(fixture.draftId,
                new ConvertInboundShipmentRequest(InboundReceiptType.PURCHASE, LocalDate.of(2026, 9, 21)));

        var request = ArgumentCaptor.forClass(com.halerp.backend.receiving.api.dto.CreateGoodsReceiptRequest.class);
        verify(goodsReceipts, times(1)).createFromInboundDraft(eq(fixture.branchId), request.capture(), eq(fixture.draftId));
        assertAll(
                () -> assertNull(request.getValue().items().getFirst().unitCost()),
                () -> assertEquals(new BigDecimal("492.000"), request.getValue().items().getFirst().quantity()),
                () -> assertEquals(fixture.producerId, request.getValue().producerId()),
                () -> assertNotNull(result));
        verify(fixture.branch).requireAllowed(BusinessMode.TRADER);
        verify(fixture.draft).convert(eq(InboundReceiptType.PURCHASE), eq(receiptId), eq(fixture.actor), any());
        verifyNoInteractions(consignmentReceipts);
    }

    @Test
    void consignmentConversionCreatesExactlyOneDraftAndNoPurchasePath() {
        UUID receiptId = UUID.randomUUID();
        ConsignmentReceiptResponse receipt = mock(ConsignmentReceiptResponse.class);
        when(receipt.id()).thenReturn(receiptId);
        when(consignmentReceipts.createFromInboundDraft(eq(fixture.branchId), any(), eq(fixture.draftId))).thenReturn(receipt);

        service.convert(fixture.draftId,
                new ConvertInboundShipmentRequest(InboundReceiptType.CONSIGNMENT, LocalDate.of(2026, 9, 21)));

        verify(consignmentReceipts, times(1)).createFromInboundDraft(eq(fixture.branchId), any(), eq(fixture.draftId));
        verify(fixture.branch).requireAllowed(BusinessMode.COMMISSION_AGENT);
        verify(fixture.draft).convert(eq(InboundReceiptType.CONSIGNMENT), eq(receiptId), eq(fixture.actor), any());
        verifyNoInteractions(goodsReceipts);
    }

    @Test
    void repeatedConversionReturnsRecordedReceiptWithoutCreatingAnother() {
        when(fixture.draft.getStatus()).thenReturn(InboundShipmentStatus.CONVERTED);
        when(fixture.draft.getConvertedReceiptType()).thenReturn(InboundReceiptType.PURCHASE);
        service.convert(fixture.draftId,
                new ConvertInboundShipmentRequest(InboundReceiptType.PURCHASE, LocalDate.of(2026, 9, 21)));
        verifyNoInteractions(goodsReceipts, consignmentReceipts);
    }

    @Test
    void branchPolicyFailurePreventsEitherReceiptCreation() {
        doThrow(new IllegalStateException("mode blocked")).when(fixture.branch).requireAllowed(BusinessMode.COMMISSION_AGENT);
        assertThrows(IllegalStateException.class, () -> service.convert(fixture.draftId,
                new ConvertInboundShipmentRequest(InboundReceiptType.CONSIGNMENT, LocalDate.of(2026, 9, 21))));
        verifyNoInteractions(goodsReceipts, consignmentReceipts);
    }

    @Test
    void unverifiedOrRemoteChangedDraftCannotConvert() {
        when(fixture.draft.isRemoteChangedAfterVerification()).thenReturn(true);
        assertThrows(HksConfigurationConflictException.class, () -> service.convert(fixture.draftId,
                new ConvertInboundShipmentRequest(InboundReceiptType.PURCHASE, LocalDate.of(2026, 9, 21))));
        verifyNoInteractions(goodsReceipts, consignmentReceipts);
    }

    private Fixture fixture() {
        UUID organizationId = UUID.randomUUID(), branchId = UUID.randomUUID(), draftId = UUID.randomUUID();
        UUID producerId = UUID.randomUUID(), productId = UUID.randomUUID(), actorId = UUID.randomUUID();
        InboundShipmentDraft draft = mock(InboundShipmentDraft.class);
        InboundShipmentLine line = mock(InboundShipmentLine.class);
        Organization organization = mock(Organization.class);
        Company company = mock(Company.class);
        Branch branch = mock(Branch.class);
        Producer producer = mock(Producer.class);
        Product product = mock(Product.class);
        HksAccount account = mock(HksAccount.class);
        HksWorkplaceMapping workplace = mock(HksWorkplaceMapping.class);
        HksIncomingObservation observation = mock(HksIncomingObservation.class);
        AppUser actor = mock(AppUser.class);
        when(current.organizationId()).thenReturn(organizationId); when(current.userId()).thenReturn(actorId);
        when(access.branch(branchId)).thenReturn(true); when(entityManager.getReference(AppUser.class, actorId)).thenReturn(actor);
        when(organization.getId()).thenReturn(organizationId); when(company.getOrganization()).thenReturn(organization);
        when(branch.getId()).thenReturn(branchId); when(branch.getCompany()).thenReturn(company);
        when(producer.getId()).thenReturn(producerId); when(product.getId()).thenReturn(productId);
        when(product.getDefaultUnit()).thenReturn(UnitOfMeasure.KG);
        when(draft.getId()).thenReturn(draftId); when(draft.getOrganization()).thenReturn(organization);
        when(draft.getAccount()).thenReturn(account); when(draft.getBranch()).thenReturn(branch);
        when(draft.getProducer()).thenReturn(producer); when(draft.getWorkplaceMapping()).thenReturn(workplace);
        when(draft.getStatus()).thenReturn(InboundShipmentStatus.VERIFIED);
        when(draft.getPartyResolutionStatus()).thenReturn(InboundResolutionStatus.MATCHED);
        when(draft.getWorkplaceResolutionStatus()).thenReturn(InboundResolutionStatus.MATCHED);
        when(account.getId()).thenReturn(UUID.randomUUID()); when(workplace.getId()).thenReturn(UUID.randomUUID());
        when(line.getVerificationStatus()).thenReturn(InboundVerificationStatus.VERIFIED);
        when(line.getProductResolutionStatus()).thenReturn(InboundResolutionStatus.MATCHED);
        when(line.getProduct()).thenReturn(product); when(line.getAcceptedQuantity()).thenReturn(new BigDecimal("492.000"));
        when(line.getSourceObservation()).thenReturn(observation); when(observation.getId()).thenReturn(UUID.randomUUID());
        when(lines.findAllByDraftIdOrderById(draftId)).thenReturn(List.of(line));
        when(sources.findAllByDraftIdOrderByAttachedAtAscIdAsc(draftId)).thenReturn(List.of());
        when(drafts.findForUpdate(draftId, organizationId)).thenReturn(Optional.of(draft));
        return new Fixture(organizationId, branchId, draftId, producerId, productId, draft, branch, actor);
    }

    private record Fixture(UUID organizationId, UUID branchId, UUID draftId, UUID producerId, UUID productId,
                           InboundShipmentDraft draft, Branch branch, AppUser actor) {}
}
