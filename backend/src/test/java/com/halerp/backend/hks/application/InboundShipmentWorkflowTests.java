package com.halerp.backend.hks.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.consignment.application.ConsignmentReceiptService;
import com.halerp.backend.hks.api.dto.CreateInboundShipmentDraftRequest;
import com.halerp.backend.hks.api.dto.VerifyInboundShipmentLineRequest;
import com.halerp.backend.hks.domain.*;
import com.halerp.backend.hks.persistence.*;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.producer.domain.Producer;
import com.halerp.backend.producer.persistence.ProducerRepository;
import com.halerp.backend.product.domain.*;
import com.halerp.backend.product.persistence.ProductRepository;
import com.halerp.backend.receiving.application.GoodsReceiptService;
import com.halerp.backend.shared.security.*;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class InboundShipmentWorkflowTests {
    private final InboundShipmentDraftRepository drafts=mock(InboundShipmentDraftRepository.class);
    private final InboundShipmentLineRepository lines=mock(InboundShipmentLineRepository.class);
    private final InboundShipmentSourceRepository sources=mock(InboundShipmentSourceRepository.class);
    private final HksIncomingObservationRepository observations=mock(HksIncomingObservationRepository.class);
    private final HksAccountRepository accounts=mock(HksAccountRepository.class);
    private final HksWorkplaceMappingRepository workplaces=mock(HksWorkplaceMappingRepository.class);
    private final HksProductMappingRepository productMappings=mock(HksProductMappingRepository.class);
    private final BranchRepository branches=mock(BranchRepository.class);
    private final ProducerRepository producers=mock(ProducerRepository.class);
    private final ProductRepository products=mock(ProductRepository.class);
    private final GoodsReceiptService goodsReceipts=mock(GoodsReceiptService.class);
    private final ConsignmentReceiptService consignments=mock(ConsignmentReceiptService.class);
    private final CurrentUser current=mock(CurrentUser.class);
    private final AccessControlService access=mock(AccessControlService.class);
    private final EntityManager entityManager=mock(EntityManager.class);
    private final AuditService audit=mock(AuditService.class);
    private final InboundShipmentWorkflowService service=new InboundShipmentWorkflowService(drafts,lines,sources,
            observations,accounts,workplaces,productMappings,branches,producers,products,goodsReceipts,
            consignments,current,access,entityManager,audit);
    private Fixture f;

    @BeforeEach void setUp(){f=fixture();}

    @Test void groupsCompatibleObservationsAndLeavesMissingResolutionsForReview(){
        var one=observation("1","PLATE-A","DOC-A",null,null,null,"P-1","V-1","U-1");
        var two=observation("2","PLATE-A","DOC-A",null,null,null,"P-2","V-2","U-1");
        selected(one,two);
        var response=service.create(f.accountId,new CreateInboundShipmentDraftRequest(f.branchId,null,null,List.of(one.getId(),two.getId())));
        assertAll(()->assertFalse(response.ambiguousGrouping()),
                ()->assertEquals(InboundShipmentStatus.REQUIRES_REVIEW,response.status()),
                ()->assertEquals(InboundResolutionStatus.UNMATCHED,response.partyResolutionStatus()),
                ()->assertEquals(InboundResolutionStatus.UNMATCHED,response.workplaceResolutionStatus()),
                ()->assertEquals(2,response.lines().size()));
    }

    @Test void ambiguousVehicleGroupingRequiresReviewWithoutDestroyingSources(){
        var one=observation("1","PLATE-A","DOC-A",null,null,null,"P-1","V-1","U-1");
        var two=observation("2","PLATE-B","DOC-A",null,null,null,"P-2","V-2","U-1");
        selected(one,two);
        var response=service.create(f.accountId,new CreateInboundShipmentDraftRequest(f.branchId,null,null,List.of(one.getId(),two.getId())));
        assertTrue(response.ambiguousGrouping());
        assertEquals(InboundShipmentStatus.REQUIRES_REVIEW,response.status());
        verify(sources,times(2)).save(any(InboundShipmentSource.class));
    }

    @Test void approvedProductPartyAndWorkplaceMappingsResolveExactly(){
        var observation=observation("1","PLATE-A","DOC-A","PARTY-1","WORK-1",null,"P-1","V-1","U-1");
        selected(observation);
        Producer producer=mock(Producer.class);when(producer.getId()).thenReturn(f.producerId);when(producer.getOrganization()).thenReturn(f.organization);
        when(producers.findAllByOrganizationIdAndNationalIdIn(f.organizationId,List.of("PARTY-1"))).thenReturn(List.of(producer));
        when(producers.findAllByOrganizationIdAndTaxNumberIn(f.organizationId,List.of("PARTY-1"))).thenReturn(List.of());
        HksWorkplaceMapping workplace=mock(HksWorkplaceMapping.class);when(workplace.getId()).thenReturn(UUID.randomUUID());
        when(workplace.isActive()).thenReturn(true);when(workplace.getVerificationStatus()).thenReturn(HksWorkplaceVerificationStatus.APPROVED);
        when(workplace.getExternalId()).thenReturn("WORK-1");
        when(workplaces.findAllByOrganizationIdAndAccountIdAndBranchId(f.organizationId,f.accountId,f.branchId)).thenReturn(List.of(workplace));
        OfficialProductVariant variant=mock(OfficialProductVariant.class);UUID variantId=UUID.randomUUID();when(variant.getId()).thenReturn(variantId);
        HksProductMapping mapping=mock(HksProductMapping.class);when(mapping.getStatus()).thenReturn(HksProductMappingStatus.APPROVED);
        when(mapping.getHksProductId()).thenReturn("P-1");when(mapping.getHksVarietyId()).thenReturn("V-1");
        when(mapping.getHksQuantityUnitId()).thenReturn("U-1");when(mapping.getOfficialVariant()).thenReturn(variant);
        when(productMappings.findAllByOrganizationIdAndAccountIdOrderByCreatedAtDesc(f.organizationId,f.accountId)).thenReturn(List.of(mapping));
        Product product=mock(Product.class);when(product.getId()).thenReturn(UUID.randomUUID());when(product.isActive()).thenReturn(true);
        when(products.findByOrganizationIdAndOfficialVariantId(f.organizationId,variantId)).thenReturn(Optional.of(product));
        var response=service.create(f.accountId,new CreateInboundShipmentDraftRequest(f.branchId,null,null,List.of(observation.getId())));
        assertAll(()->assertEquals(InboundResolutionStatus.MATCHED,response.partyResolutionStatus()),
                ()->assertEquals(InboundResolutionStatus.MATCHED,response.workplaceResolutionStatus()),
                ()->assertEquals(InboundResolutionStatus.MATCHED,response.lines().getFirst().productResolutionStatus()),
                ()->assertEquals(InboundShipmentStatus.READY_FOR_VERIFICATION,response.status()));
    }

    @Test void mismatchedExplicitWorkplaceCannotBeMarkedMatched(){
        var observation=observation("1","PLATE-A","DOC-A",null,"REMOTE-WORK",null,"P-1","V-1","U-1");selected(observation);
        HksWorkplaceMapping workplace=mock(HksWorkplaceMapping.class);UUID mappingId=UUID.randomUUID();when(workplace.getId()).thenReturn(mappingId);
        when(workplace.isActive()).thenReturn(true);when(workplace.getVerificationStatus()).thenReturn(HksWorkplaceVerificationStatus.APPROVED);
        when(workplace.getExternalId()).thenReturn("OTHER-WORK");
        when(workplaces.findAllByOrganizationIdAndAccountIdAndBranchId(f.organizationId,f.accountId,f.branchId)).thenReturn(List.of(workplace));
        var response=service.create(f.accountId,new CreateInboundShipmentDraftRequest(f.branchId,null,mappingId,List.of(observation.getId())));
        assertEquals(InboundResolutionStatus.REQUIRES_REVIEW,response.workplaceResolutionStatus());
    }

    @Test void observationFromAnotherAccountIsIndistinguishableFromNotFound(){
        var observation=observation("1","PLATE-A","DOC-A",null,null,null,"P-1","V-1","U-1");
        HksAccount foreign=mock(HksAccount.class);when(foreign.getId()).thenReturn(UUID.randomUUID());when(observation.getAccount()).thenReturn(foreign);
        selected(observation);
        assertThrows(HksResourceNotFoundException.class,()->service.create(f.accountId,
                new CreateInboundShipmentDraftRequest(f.branchId,null,null,List.of(observation.getId()))));
        verify(drafts,never()).saveAndFlush(any());
    }

    @Test void assignedObservationCannotBeGroupedTwice(){
        var observation=observation("1","PLATE-A","DOC-A",null,null,null,"P-1","V-1","U-1");selected(observation);
        when(sources.existsByObservationId(observation.getId())).thenReturn(true);
        assertThrows(HksConfigurationConflictException.class,()->service.create(f.accountId,
                new CreateInboundShipmentDraftRequest(f.branchId,null,null,List.of(observation.getId()))));
    }

    @Test void convertedEvidenceCannotBeVerifiedAgain() {
        UUID draftId = UUID.randomUUID();
        InboundShipmentDraft terminal = mock(InboundShipmentDraft.class);
        when(terminal.getBranch()).thenReturn(f.branch);
        when(terminal.getStatus()).thenReturn(InboundShipmentStatus.CONVERTED);
        when(drafts.findForUpdate(draftId, f.organizationId)).thenReturn(Optional.of(terminal));

        assertThrows(HksConfigurationConflictException.class, () -> service.verifyLine(draftId, UUID.randomUUID(),
                new VerifyInboundShipmentLineRequest(null, null, null, BigDecimal.ONE, null, null, null)));

        verify(lines, never()).findForUpdate(any(), any());
        verify(lines, never()).saveAndFlush(any());
    }

    @Test void cancelledDraftIsRejectedBeforeRemoteEnrichmentLookup() {
        UUID draftId = UUID.randomUUID();
        InboundShipmentDraft terminal = mock(InboundShipmentDraft.class);
        when(terminal.getBranch()).thenReturn(f.branch);
        when(terminal.getStatus()).thenReturn(InboundShipmentStatus.CANCELLED);
        when(drafts.findByIdAndOrganizationId(draftId, f.organizationId)).thenReturn(Optional.of(terminal));
        HksReadQueryService queries = mock(HksReadQueryService.class);
        HksIncomingObservationWriter writer = mock(HksIncomingObservationWriter.class);
        InboundShipmentEnrichmentService enrichment = new InboundShipmentEnrichmentService(service, queries, writer);

        assertThrows(HksConfigurationConflictException.class, () -> enrichment.enrichBulkKunye(draftId));

        verifyNoInteractions(queries, writer);
    }

    private void selected(HksIncomingObservation... selected){when(observations.findAllByIdInAndOrganizationId(any(),eq(f.organizationId))).thenReturn(List.of(selected));}
    private HksIncomingObservation observation(String key,String plate,String document,String party,String workplace,
            String contentSuffix,String product,String variety,String unit){
        HksIncomingObservation row=mock(HksIncomingObservation.class);UUID id=UUID.randomUUID();
        when(row.getId()).thenReturn(id);when(row.getAccount()).thenReturn(f.account);when(row.getSourceOperation()).thenReturn("incoming");
        when(row.getCorrelationKey()).thenReturn("UID:"+key);when(row.getContentHash()).thenReturn("a".repeat(63)+(contentSuffix==null?key.substring(0,1):contentSuffix));
        when(row.getVehiclePlate()).thenReturn(plate);when(row.getDocumentNumber()).thenReturn(document);when(row.getNotificationDateRaw()).thenReturn("2026-09-21T10:00:00");
        when(row.getProducerIdentifier()).thenReturn(party);when(row.getDestinationWorkplaceExternalId()).thenReturn(workplace);
        when(row.getExternalKunyeNo()).thenReturn(key);when(row.getProductExternalId()).thenReturn(product);
        when(row.getVarietyExternalId()).thenReturn(variety);when(row.getQuantityUnitExternalId()).thenReturn(unit);
        when(row.getDeclaredQuantity()).thenReturn(new BigDecimal("500.000"));when(row.getQuantityUnitName()).thenReturn("KG");
        return row;
    }
    private Fixture fixture(){UUID orgId=UUID.randomUUID(),accountId=UUID.randomUUID(),branchId=UUID.randomUUID(),producerId=UUID.randomUUID(),actorId=UUID.randomUUID();
        Organization organization=mock(Organization.class);HksAccount account=mock(HksAccount.class);Branch branch=mock(Branch.class);Company company=mock(Company.class);AppUser actor=mock(AppUser.class);
        when(organization.getId()).thenReturn(orgId);when(account.getId()).thenReturn(accountId);when(account.getOrganization()).thenReturn(organization);
        when(branch.getId()).thenReturn(branchId);when(branch.getCompany()).thenReturn(company);when(company.getOrganization()).thenReturn(organization);
        when(current.organizationId()).thenReturn(orgId);when(current.userId()).thenReturn(actorId);when(access.branch(branchId)).thenReturn(true);
        when(entityManager.getReference(AppUser.class,actorId)).thenReturn(actor);when(accounts.findByIdForUpdate(accountId,orgId)).thenReturn(Optional.of(account));
        when(branches.findByIdForUpdate(branchId)).thenReturn(Optional.of(branch));when(observations.findDraftIdsByCorrelation(any(),any(),anyString(),anyString())).thenReturn(List.of());
        when(drafts.saveAndFlush(any())).thenAnswer(inv->{InboundShipmentDraft value=inv.getArgument(0);ReflectionTestUtils.setField(value,"id",UUID.randomUUID());return value;});
        return new Fixture(orgId,accountId,branchId,producerId,organization,account,branch);}
    private record Fixture(UUID organizationId,UUID accountId,UUID branchId,UUID producerId,Organization organization,HksAccount account,Branch branch){}
}
