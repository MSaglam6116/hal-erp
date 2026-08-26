package com.halerp.backend.organization.application;

import com.halerp.backend.organization.api.dto.CreateOrganizationRequest;
import com.halerp.backend.organization.api.dto.OrganizationResponse;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class OrganizationService {

    private final OrganizationRepository organizationRepository;

    public OrganizationService(OrganizationRepository organizationRepository) {
        this.organizationRepository = organizationRepository;
    }

    @Transactional
    public OrganizationResponse create(CreateOrganizationRequest request) {
        String code = normalizeCode(request.code());
        if (organizationRepository.existsByCode(code)) {
            throw new DuplicateOrganizationCodeException(code);
        }

        Organization organization = new Organization(request.name().trim(), code);
        try {
            return toResponse(organizationRepository.saveAndFlush(organization));
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateOrganizationCodeException(code);
        }
    }

    @Transactional(readOnly = true)
    public List<OrganizationResponse> findAll() {
        return organizationRepository.findAllByOrderByNameAsc().stream()
                .map(OrganizationService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public OrganizationResponse findById(UUID id) {
        return toResponse(getOrganization(id));
    }

    @Transactional
    public OrganizationResponse updateActive(UUID id, boolean active) {
        Organization organization = getOrganization(id);
        organization.setActive(active);
        return toResponse(organizationRepository.saveAndFlush(organization));
    }

    Organization getOrganization(UUID id) {
        return organizationRepository.findById(id)
                .orElseThrow(() -> new OrganizationNotFoundException(id));
    }

    private static String normalizeCode(String code) {
        return code.trim().toUpperCase(Locale.ROOT);
    }

    private static OrganizationResponse toResponse(Organization organization) {
        return new OrganizationResponse(
                organization.getId(), organization.getName(), organization.getCode(),
                organization.isActive(), organization.getCreatedAt(), organization.getUpdatedAt());
    }
}
