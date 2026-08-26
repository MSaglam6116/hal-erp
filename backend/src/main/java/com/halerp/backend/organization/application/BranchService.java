package com.halerp.backend.organization.application;

import com.halerp.backend.organization.api.dto.BranchResponse;
import com.halerp.backend.organization.api.dto.CreateBranchRequest;
import com.halerp.backend.organization.domain.Branch;
import com.halerp.backend.organization.domain.Company;
import com.halerp.backend.organization.persistence.BranchRepository;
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

    public BranchService(BranchRepository branchRepository, CompanyService companyService) {
        this.branchRepository = branchRepository;
        this.companyService = companyService;
    }

    @Transactional
    public BranchResponse create(UUID companyId, CreateBranchRequest request) {
        Company company = companyService.getCompany(companyId);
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
                trimToNull(request.phone()));
        try {
            return toResponse(branchRepository.saveAndFlush(branch));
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
    public BranchResponse findById(UUID id) {
        return toResponse(getBranch(id));
    }

    @Transactional
    public BranchResponse updateActive(UUID id, boolean active) {
        Branch branch = getBranch(id);
        branch.setActive(active);
        return toResponse(branchRepository.saveAndFlush(branch));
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
                branch.isActive(), branch.getCreatedAt(), branch.getUpdatedAt());
    }
}
