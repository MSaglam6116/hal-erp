package com.halerp.backend.organization.application;

import com.halerp.backend.organization.api.dto.CompanyResponse;
import com.halerp.backend.organization.api.dto.CreateCompanyRequest;
import com.halerp.backend.organization.domain.Company;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.CompanyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class CompanyService {

    private final CompanyRepository companyRepository;
    private final OrganizationService organizationService;

    public CompanyService(CompanyRepository companyRepository, OrganizationService organizationService) {
        this.companyRepository = companyRepository;
        this.organizationService = organizationService;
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
                trimToNull(request.phone()),
                trimToNull(request.email()));
        return toResponse(companyRepository.save(company));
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
        Company company = getCompany(id);
        company.setActive(active);
        return toResponse(companyRepository.saveAndFlush(company));
    }

    Company getCompany(UUID id) {
        return companyRepository.findById(id)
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
