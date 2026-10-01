package com.halerp.backend.organization.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.inventory.domain.StockTransferStatus;
import com.halerp.backend.inventory.persistence.*;
import com.halerp.backend.organization.api.dto.UpdateOperatingModeRequest;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.organization.persistence.*;
import com.halerp.backend.receiving.domain.GoodsReceiptStatus;
import com.halerp.backend.receiving.persistence.GoodsReceiptRepository;
import com.halerp.backend.consignment.persistence.ConsignmentReceiptRepository;
import com.halerp.backend.sale.domain.SaleStatus;
import com.halerp.backend.sale.persistence.SaleRepository;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class OrganizationStructureServiceTests {
    private final CompanyRepository companies=mock(CompanyRepository.class); private final BranchRepository branches=mock(BranchRepository.class);
    private final OrganizationService organizations=mock(OrganizationService.class); private final AuditService audit=mock(AuditService.class);
    private final GoodsReceiptRepository receipts=mock(GoodsReceiptRepository.class); private final SaleRepository sales=mock(SaleRepository.class);
    private final ConsignmentReceiptRepository consignments=mock(ConsignmentReceiptRepository.class);
    private final StockTransferRepository transfers=mock(StockTransferRepository.class); private final InventoryMovementRepository movements=mock(InventoryMovementRepository.class);
    private final CompanyService companyService=new CompanyService(companies,organizations,branches,audit);
    private final BranchService branchService=new BranchService(branches,companyService,receipts,consignments,sales,transfers,movements,audit);

    @Test void activeBranchBlocksCompanyDeactivationWithoutAudit(){Company company=company(true);when(companies.findByIdForUpdate(company.getId())).thenReturn(Optional.of(company));when(branches.existsByCompanyIdAndActiveTrue(company.getId())).thenReturn(true);assertThatThrownBy(()->companyService.updateActive(company.getId(),false)).isInstanceOf(OrganizationStructureConflictException.class).hasMessageContaining("aktif şubeleri");assertThat(company.isActive()).isTrue();verifyNoInteractions(audit);}
    @Test void companyDeactivationAndReactivationDoNotCascadeBranches(){Company company=company(true);when(companies.findByIdForUpdate(company.getId())).thenReturn(Optional.of(company));when(companies.saveAndFlush(any())).thenAnswer(i->i.getArgument(0));companyService.updateActive(company.getId(),false);assertThat(company.isActive()).isFalse();companyService.updateActive(company.getId(),true);assertThat(company.isActive()).isTrue();verify(audit).record(eq(company.getOrganization().getId()),isNull(),eq(AuditEntityType.COMPANY),eq(company.getId()),eq(AuditAction.DEACTIVATE),anyMap());verify(audit).record(eq(company.getOrganization().getId()),isNull(),eq(AuditEntityType.COMPANY),eq(company.getId()),eq(AuditAction.ACTIVATE),anyMap());}
    @Test void draftDependenciesAndInventoryEachBlockBranchDeactivation(){Branch branch=branch(true);stubLifecycle(branch);when(receipts.existsByBranchIdAndStatus(branch.getId(),GoodsReceiptStatus.DRAFT)).thenReturn(true);assertBlocked(branch,"taslak mal kabul");reset(receipts);when(sales.existsByBranchIdAndStatus(branch.getId(),SaleStatus.DRAFT)).thenReturn(true);assertBlocked(branch,"taslak satış");reset(sales);when(transfers.existsByStatusAndSourceBranchIdOrStatusAndDestinationBranchId(StockTransferStatus.DRAFT,branch.getId(),StockTransferStatus.DRAFT,branch.getId())).thenReturn(true);assertBlocked(branch,"taslak stok transferi");reset(transfers);when(movements.hasNonZeroInventory(branch.getId())).thenReturn(true);assertBlocked(branch,"stok bulunduğu");verifyNoInteractions(audit);}
    @Test void cleanBranchDeactivatesAndInactiveParentBlocksReactivation(){Branch branch=branch(true);stubLifecycle(branch);when(branches.saveAndFlush(any())).thenAnswer(i->i.getArgument(0));branchService.updateActive(branch.getId(),false);assertThat(branch.isActive()).isFalse();branch.getCompany().setActive(false);assertThatThrownBy(()->branchService.updateActive(branch.getId(),true)).isInstanceOf(OrganizationStructureConflictException.class).hasMessageContaining("Önce şirketi");verify(audit).record(eq(branch.getCompany().getOrganization().getId()),eq(branch.getId()),eq(AuditEntityType.BRANCH),eq(branch.getId()),eq(AuditAction.DEACTIVATE),anyMap());}

    @Test
    void updateActiveLocksCompanyBeforeBranchAndPreservesMutationAndAudit() {
        Branch branch = branch(true);
        stubLifecycle(branch);
        when(branches.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var response = branchService.updateActive(branch.getId(), false);

        InOrder locks = inOrder(branches, companies);
        locks.verify(branches).findCompanyIdById(branch.getId());
        locks.verify(companies).findByIdForUpdate(branch.getCompany().getId());
        locks.verify(branches).findByIdForUpdate(branch.getId());
        assertThat(response.active()).isFalse();
        verify(audit).record(branch.getCompany().getOrganization().getId(), branch.getId(),
                AuditEntityType.BRANCH, branch.getId(), AuditAction.DEACTIVATE,
                Map.of("code", branch.getCode(), "fromActive", true, "toActive", false));
    }

    @Test
    void updateOperatingModeUsesTheSameCompanyBeforeBranchOrderAndPreservesAudit() {
        Branch branch = branch(true);
        stubLifecycle(branch);
        when(branches.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var response = branchService.updateOperatingMode(branch.getId(),
                new UpdateOperatingModeRequest(OperatingModePolicy.MIXED, BusinessMode.COMMISSION_AGENT));

        InOrder locks = inOrder(branches, companies);
        locks.verify(branches).findCompanyIdById(branch.getId());
        locks.verify(companies).findByIdForUpdate(branch.getCompany().getId());
        locks.verify(branches).findByIdForUpdate(branch.getId());
        assertThat(response.operatingModePolicy()).isEqualTo(OperatingModePolicy.MIXED);
        assertThat(response.defaultBusinessMode()).isEqualTo(BusinessMode.COMMISSION_AGENT);
        verify(audit).record(branch.getCompany().getOrganization().getId(), branch.getId(),
                AuditEntityType.BRANCH, branch.getId(), AuditAction.UPDATE,
                Map.of("fromOperatingModePolicy", OperatingModePolicy.TRADER_ONLY,
                        "toOperatingModePolicy", OperatingModePolicy.MIXED,
                        "fromDefaultBusinessMode", BusinessMode.TRADER,
                        "toDefaultBusinessMode", BusinessMode.COMMISSION_AGENT));
    }

    @Test
    void changedBranchParentIsRejectedAfterBothLocksWithoutMutationOrAudit() {
        Branch observedBranch = branch(true);
        Branch lockedBranch = branch(true);
        when(branches.findCompanyIdById(observedBranch.getId()))
                .thenReturn(Optional.of(observedBranch.getCompany().getId()));
        when(companies.findByIdForUpdate(observedBranch.getCompany().getId()))
                .thenReturn(Optional.of(observedBranch.getCompany()));
        when(branches.findByIdForUpdate(observedBranch.getId())).thenReturn(Optional.of(lockedBranch));

        assertThatThrownBy(() -> branchService.updateOperatingMode(observedBranch.getId(),
                new UpdateOperatingModeRequest(OperatingModePolicy.MIXED, BusinessMode.COMMISSION_AGENT)))
                .isInstanceOf(OrganizationStructureConflictException.class)
                .hasMessageContaining("şirket ilişkisi");

        assertThat(lockedBranch.getOperatingModePolicy()).isEqualTo(OperatingModePolicy.TRADER_ONLY);
        verify(branches, never()).saveAndFlush(any());
        verifyNoInteractions(audit);
    }
    private void assertBlocked(Branch branch,String text){assertThatThrownBy(()->branchService.updateActive(branch.getId(),false)).isInstanceOf(OrganizationStructureConflictException.class).hasMessageContaining(text);assertThat(branch.isActive()).isTrue();}
    @Test
    void activeMutationPreservesTheOperatingModeReadUnderTheBranchLock() {
        Branch branch = branch(true);
        branch.configureOperatingMode(OperatingModePolicy.MIXED, BusinessMode.COMMISSION_AGENT);
        stubLifecycle(branch);
        when(branches.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var response = branchService.updateActive(branch.getId(), false);

        assertThat(response.active()).isFalse();
        assertThat(response.operatingModePolicy()).isEqualTo(OperatingModePolicy.MIXED);
        assertThat(response.defaultBusinessMode()).isEqualTo(BusinessMode.COMMISSION_AGENT);
        verify(branches, never()).findById(any());
        verify(branches).saveAndFlush(same(branch));
    }

    @Test
    void modeMutationPreservesTheInactiveStateReadUnderTheBranchLock() {
        Branch branch = branch(false);
        stubLifecycle(branch);
        when(branches.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var response = branchService.updateOperatingMode(branch.getId(),
                new UpdateOperatingModeRequest(OperatingModePolicy.MIXED, BusinessMode.COMMISSION_AGENT));

        assertThat(response.active()).isFalse();
        assertThat(response.operatingModePolicy()).isEqualTo(OperatingModePolicy.MIXED);
        verify(branches, never()).findById(any());
        verify(branches).saveAndFlush(same(branch));
    }

    @Test
    void changedOrganizationIsRejectedWithoutMutationOrAudit() {
        Branch lockedBranch = branch(true);
        Company lockedCompany = company(true);
        ReflectionTestUtils.setField(lockedCompany, "id", lockedBranch.getCompany().getId());
        when(branches.findCompanyIdById(lockedBranch.getId()))
                .thenReturn(Optional.of(lockedCompany.getId()));
        when(companies.findByIdForUpdate(lockedCompany.getId())).thenReturn(Optional.of(lockedCompany));
        when(branches.findByIdForUpdate(lockedBranch.getId())).thenReturn(Optional.of(lockedBranch));

        assertThatThrownBy(() -> branchService.updateActive(lockedBranch.getId(), false))
                .isInstanceOf(OrganizationStructureConflictException.class)
                .hasMessageContaining("şirket ilişkisi");
        assertThat(lockedBranch.isActive()).isTrue();
        verify(branches, never()).saveAndFlush(any());
        verifyNoInteractions(audit);
    }

    private void stubLifecycle(Branch branch){when(branches.findCompanyIdById(branch.getId())).thenReturn(Optional.of(branch.getCompany().getId()));when(companies.findByIdForUpdate(branch.getCompany().getId())).thenReturn(Optional.of(branch.getCompany()));when(branches.findByIdForUpdate(branch.getId())).thenReturn(Optional.of(branch));}
    private Company company(boolean active){Organization organization=new Organization("Org","ORG");ReflectionTestUtils.setField(organization,"id",UUID.randomUUID());Company company=new Company(organization,"Company",null,null,null,null,null);ReflectionTestUtils.setField(company,"id",UUID.randomUUID());ReflectionTestUtils.setField(company,"active",active);return company;}
    private Branch branch(boolean active){Company company=company(true);Branch branch=new Branch(company,"Branch","BR","City",null,null,null);ReflectionTestUtils.setField(branch,"id",UUID.randomUUID());ReflectionTestUtils.setField(branch,"active",active);return branch;}
}
