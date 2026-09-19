package com.halerp.backend.organization.application;

import com.halerp.backend.shared.validation.InputRules;

import com.halerp.backend.organization.api.dto.CompanyResponse;
import com.halerp.backend.organization.api.dto.CreateCompanyRequest;
import com.halerp.backend.organization.domain.Company;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.CompanyRepository;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.AuditAction;
import com.halerp.backend.audit.domain.AuditEntityType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class CompanyService {

    private final CompanyRepository companyRepository;
    private final OrganizationService organizationService;
    private final BranchRepository branchRepository;
    private final AuditService auditService;

    public CompanyService(CompanyRepository companyRepository, OrganizationService organizationService,
                          BranchRepository branchRepository, AuditService auditService) {
        this.companyRepository = companyRepository;
        this.organizationService = organizationService;
        this.branchRepository = branchRepository;
        this.auditService = auditService;
    }

    @Transactional
    public CompanyResponse create(UUID organizationId, CreateCompanyRequest request) {
        Organization organization = organizationService.getOrganization(organizationId);
        Company company = new Company(
                organization,
                request.name().trim(),
                trimToNull(request.legalName()),
                trimToNull(request.taxNumber()),
                trimToNull(request.taxOffice()),
                InputRules.normalizePhone(request.phone()),
                InputRules.normalizeEmail(request.email()));
        company = companyRepository.saveAndFlush(company);
        auditService.record(organizationId, null, AuditEntityType.COMPANY, company.getId(),
                AuditAction.CREATE, java.util.Map.of());
        return toResponse(company);
    }

    @Transactional(readOnly = true)
    public List<CompanyResponse> findByOrganization(UUID organizationId) {
        organizationService.getOrganization(organizationId);
        return companyRepository.findAllByOrganizationIdOrderByNameAsc(organizationId).stream()
                .map(CompanyService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public CompanyResponse findById(UUID id) {
        return toResponse(getCompany(id));
    }

    @Transactional
    public CompanyResponse updateActive(UUID id, boolean active) {
        Company company = companyRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new CompanyNotFoundException(id));
        if (company.isActive() == active) return toResponse(company);
        if (!active && branchRepository.existsByCompanyIdAndActiveTrue(id)) {
            throw new OrganizationStructureConflictException(
                    "Şirket pasife alınmadan önce tüm aktif şubeleri pasife almalısınız.");
        }
        boolean previous = company.isActive();
        company.setActive(active);
        company = companyRepository.saveAndFlush(company);
        auditService.record(company.getOrganization().getId(), null, AuditEntityType.COMPANY,
                company.getId(), active ? AuditAction.ACTIVATE : AuditAction.DEACTIVATE,
                java.util.Map.of("fromActive", previous, "toActive", active));
        return toResponse(company);
    }

    Company getCompany(UUID id) {
        return companyRepository.findById(id)
                .orElseThrow(() -> new CompanyNotFoundException(id));
    }

    Company getCompanyForUpdate(UUID id) {
        return companyRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new CompanyNotFoundException(id));
    }

    private static CompanyResponse toResponse(Company company) {
        return new CompanyResponse(
                company.getId(), company.getOrganization().getId(), company.getName(),
                company.getLegalName(), company.getTaxNumber(), company.getTaxOffice(),
                company.getPhone(), company.getEmail(), company.isActive(),
                company.getCreatedAt(), company.getUpdatedAt());
    }

    private static String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
