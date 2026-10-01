package com.halerp.backend.organization.application;

import com.halerp.backend.shared.validation.InputRules;

import com.halerp.backend.organization.api.dto.BranchResponse;
import com.halerp.backend.organization.api.dto.CreateBranchRequest;
import com.halerp.backend.organization.api.dto.UpdateOperatingModeRequest;
import com.halerp.backend.organization.domain.Branch;
import com.halerp.backend.organization.domain.Company;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.receiving.domain.GoodsReceiptStatus;
import com.halerp.backend.receiving.persistence.GoodsReceiptRepository;
import com.halerp.backend.consignment.domain.ConsignmentReceiptStatus;
import com.halerp.backend.consignment.persistence.ConsignmentReceiptRepository;
import com.halerp.backend.sale.domain.SaleStatus;
import com.halerp.backend.sale.persistence.SaleRepository;
import com.halerp.backend.inventory.domain.StockTransferStatus;
import com.halerp.backend.inventory.persistence.InventoryMovementRepository;
import com.halerp.backend.inventory.persistence.StockTransferRepository;
import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.AuditAction;
import com.halerp.backend.audit.domain.AuditEntityType;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class BranchService {

    private final BranchRepository branchRepository;
    private final CompanyService companyService;
    private final GoodsReceiptRepository receiptRepository;
    private final ConsignmentReceiptRepository consignmentReceiptRepository;
    private final SaleRepository saleRepository;
    private final StockTransferRepository transferRepository;
    private final InventoryMovementRepository movementRepository;
    private final AuditService auditService;

    public BranchService(BranchRepository branchRepository, CompanyService companyService,
                         GoodsReceiptRepository receiptRepository,
                         ConsignmentReceiptRepository consignmentReceiptRepository, SaleRepository saleRepository,
                         StockTransferRepository transferRepository, InventoryMovementRepository movementRepository,
                         AuditService auditService) {
        this.branchRepository = branchRepository;
        this.companyService = companyService;
        this.receiptRepository = receiptRepository;
        this.consignmentReceiptRepository = consignmentReceiptRepository;
        this.saleRepository = saleRepository;
        this.transferRepository = transferRepository;
        this.movementRepository = movementRepository;
        this.auditService = auditService;
    }

    @Transactional
    public BranchResponse create(UUID companyId, CreateBranchRequest request) {
        Company company = companyService.getCompanyForUpdate(companyId);
        if (!company.isActive()) {
            throw new OrganizationStructureConflictException("Pasif şirket altında yeni şube oluşturulamaz.");
        }
        String code = normalizeCode(request.code());
        if (branchRepository.existsByCompanyIdAndCode(companyId, code)) {
            throw new DuplicateBranchCodeException(companyId, code);
        }

        Branch branch = new Branch(
                company,
                request.name().trim(),
                code,
                request.city().trim(),
                trimToNull(request.district()),
                trimToNull(request.address()),
                InputRules.normalizePhone(request.phone()));
        try {
            branch = branchRepository.saveAndFlush(branch);
            auditService.record(company.getOrganization().getId(), branch.getId(), AuditEntityType.BRANCH,
                    branch.getId(), AuditAction.CREATE, java.util.Map.of("code", branch.getCode()));
            return toResponse(branch);
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateBranchCodeException(companyId, code);
        }
    }

    @Transactional(readOnly = true)
    public List<BranchResponse> findByCompany(UUID companyId) {
        companyService.getCompany(companyId);
        return branchRepository.findAllByCompanyIdOrderByNameAsc(companyId).stream()
                .map(BranchService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<BranchResponse> findByOrganization(UUID organizationId) {
        return branchRepository.findAllByCompanyOrganizationIdOrderByCompanyNameAscNameAsc(organizationId).stream()
                .map(BranchService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public BranchResponse findById(UUID id) {
        return toResponse(getBranch(id));
    }

    @Transactional
    public BranchResponse updateActive(UUID id, boolean active) {
        Branch branch = lockBranchInHierarchyOrder(id);
        if (branch.isActive() == active) return toResponse(branch);
        if (active && !branch.getCompany().isActive()) {
            throw new OrganizationStructureConflictException(
                    "Pasif şirkete bağlı şube aktif edilemez. Önce şirketi aktif edin.");
        }
        if (!active) ensureDeactivationAllowed(branch);
        boolean previous = branch.isActive();
        branch.setActive(active);
        branch = branchRepository.saveAndFlush(branch);
        auditService.record(branch.getCompany().getOrganization().getId(), branch.getId(),
                AuditEntityType.BRANCH, branch.getId(), active ? AuditAction.ACTIVATE : AuditAction.DEACTIVATE,
                java.util.Map.of("code", branch.getCode(), "fromActive", previous, "toActive", active));
        return toResponse(branch);
    }

    @Transactional
    public BranchResponse updateOperatingMode(UUID id, UpdateOperatingModeRequest request) {
        Branch branch = lockBranchInHierarchyOrder(id);
        var previousPolicy = branch.getOperatingModePolicy();
        var previousDefault = branch.getDefaultBusinessMode();
        try {
            branch.configureOperatingMode(request.policy(), request.defaultMode());
        } catch (IllegalArgumentException exception) {
            throw new OrganizationStructureConflictException(exception.getMessage());
        }
        branch = branchRepository.saveAndFlush(branch);
        auditService.record(branch.getCompany().getOrganization().getId(), branch.getId(),
                AuditEntityType.BRANCH, branch.getId(), AuditAction.UPDATE,
                java.util.Map.of("fromOperatingModePolicy", previousPolicy,
                        "toOperatingModePolicy", branch.getOperatingModePolicy(),
                        "fromDefaultBusinessMode", previousDefault,
                        "toDefaultBusinessMode", branch.getDefaultBusinessMode()));
        return toResponse(branch);
    }

    /** Organization hierarchy mutations lock parent before child: company -> branch. */
    private Branch lockBranchInHierarchyOrder(UUID id) {
        // Resolve only the parent ID so no mutable Branch is cached before the locks.
        UUID companyId = branchRepository.findCompanyIdById(id)
                .orElseThrow(() -> new BranchNotFoundException(id));
        Company lockedCompany = companyService.getCompanyForUpdate(companyId);
        Branch lockedBranch = branchRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new BranchNotFoundException(id));
        if (!lockedCompany.getId().equals(lockedBranch.getCompany().getId())
                || !lockedCompany.getOrganization().getId().equals(
                        lockedBranch.getCompany().getOrganization().getId())) {
            throw new OrganizationStructureConflictException(
                    "Şubenin şirket ilişkisi işlem sırasında değişti. İşlemi yeniden deneyin.");
        }
        return lockedBranch;
    }

    private void ensureDeactivationAllowed(Branch branch) {
        UUID id = branch.getId();
        if (receiptRepository.existsByBranchIdAndStatus(id, GoodsReceiptStatus.DRAFT))
            throw new OrganizationStructureConflictException("Şubede taslak mal kabul bulunduğu için pasife alınamaz.");
        if (consignmentReceiptRepository.existsByBranchIdAndStatus(id, ConsignmentReceiptStatus.DRAFT))
            throw new OrganizationStructureConflictException(
                    "Şubede taslak emanet mal kabul bulunduğu için pasife alınamaz.");
        if (saleRepository.existsByBranchIdAndStatus(id, SaleStatus.DRAFT))
            throw new OrganizationStructureConflictException("Şubede taslak satış bulunduğu için pasife alınamaz.");
        if (transferRepository.existsByStatusAndSourceBranchIdOrStatusAndDestinationBranchId(
                StockTransferStatus.DRAFT, id, StockTransferStatus.DRAFT, id))
            throw new OrganizationStructureConflictException("Şubenin dahil olduğu taslak stok transferi bulunduğu için pasife alınamaz.");
        if (movementRepository.hasNonZeroInventory(id))
            throw new OrganizationStructureConflictException(
                    "Şubede stok bulunduğu için pasife alınamaz. Önce stokları transfer edin veya kontrollü şekilde düzeltin.");
    }

    private Branch getBranch(UUID id) {
        return branchRepository.findById(id)
                .orElseThrow(() -> new BranchNotFoundException(id));
    }

    private static String normalizeCode(String code) {
        return code.trim().toUpperCase(Locale.ROOT);
    }

    private static String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private static BranchResponse toResponse(Branch branch) {
        return new BranchResponse(
                branch.getId(), branch.getCompany().getId(), branch.getName(), branch.getCode(),
                branch.getCity(), branch.getDistrict(), branch.getAddress(), branch.getPhone(),
                branch.isActive(), branch.getOperatingModePolicy(), branch.getDefaultBusinessMode(),
                branch.getCreatedAt(), branch.getUpdatedAt());
    }
}
