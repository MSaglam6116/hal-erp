package com.halerp.backend.organization.application;

import com.halerp.backend.organization.api.dto.CreateOrganizationRequest;
import com.halerp.backend.organization.api.dto.OrganizationResponse;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.OrganizationRepository;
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
public class OrganizationService {

    private final OrganizationRepository organizationRepository;
    private final AuditService auditService;

    public OrganizationService(OrganizationRepository organizationRepository, AuditService auditService) {
        this.organizationRepository = organizationRepository;
        this.auditService = auditService;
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
        boolean previous = organization.isActive();
        organization.setActive(active);
        Organization saved = organizationRepository.saveAndFlush(organization);
        auditService.recordPlatform(id, AuditEntityType.ORGANIZATION, id,
                active ? AuditAction.ACTIVATE : AuditAction.DEACTIVATE,
                java.util.Map.of("fromActive", previous, "toActive", active, "code", saved.getCode()));
        return toResponse(saved);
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
