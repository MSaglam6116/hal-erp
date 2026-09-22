package com.halerp.backend.hks.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.hks.api.dto.*;
import com.halerp.backend.hks.domain.*;
import com.halerp.backend.hks.persistence.*;
import com.halerp.backend.organization.domain.Branch;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.EntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class HksWorkplaceMappingService {
    private final HksWorkplaceMappingRepository repository;
    private final HksAccountRepository accountRepository;
    private final BranchRepository branchRepository;
    private final CurrentUser currentUser;
    private final AuditService auditService;
    private final EntityManager entityManager;
    public HksWorkplaceMappingService(HksWorkplaceMappingRepository repository,
            HksAccountRepository accountRepository, BranchRepository branchRepository,
            CurrentUser currentUser, AuditService auditService, EntityManager entityManager) {
        this.repository = repository;
        this.accountRepository = accountRepository;
        this.branchRepository = branchRepository;
        this.currentUser = currentUser;
        this.auditService = auditService;
        this.entityManager = entityManager;
    }

    @Transactional
    public HksWorkplaceMappingResponse create(CreateHksWorkplaceMappingRequest request) {
        UUID organizationId = currentUser.organizationId();
        HksAccount account = accountRepository.findByIdAndOrganizationId(request.accountId(), organizationId)
                .orElseThrow(HksResourceNotFoundException::new);
        Branch branch = branchRepository.findById(request.branchId())
                .filter(value -> value.getCompany().getOrganization().getId().equals(organizationId))
                .orElseThrow(HksResourceNotFoundException::new);
        HksWorkplaceMapping mapping = new HksWorkplaceMapping(account.getOrganization(), account, branch,
                request.externalWorkplaceType(), request.externalId(), request.displayNameSnapshot());
        try { mapping = repository.saveAndFlush(mapping); }
        catch (DataIntegrityViolationException exception) {
            throw new HksConfigurationConflictException("This external workplace is already mapped");
        }
        auditService.record(organizationId, branch.getId(), AuditEntityType.HKS_WORKPLACE_MAPPING,
                mapping.getId(), AuditAction.CREATE,
                Map.of("externalWorkplaceType", mapping.getExternalWorkplaceType(),
                        "mappingStatus", mapping.getVerificationStatus()));
        return toResponse(mapping);
    }

    @Transactional(readOnly = true)
    public List<HksWorkplaceMappingResponse> findAll() {
        return repository.findAllByOrganizationIdOrderByCreatedAtDesc(currentUser.organizationId()).stream()
                .map(HksWorkplaceMappingService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public HksWorkplaceMappingResponse findById(UUID id) { return toResponse(get(id)); }

    @Transactional
    public HksWorkplaceMappingResponse activate(UUID id) {
        HksWorkplaceMapping mapping = getForUpdate(id);
        mapping.approveAndActivate(entityManager.getReference(AppUser.class, currentUser.userId()), Instant.now());
        mapping = repository.saveAndFlush(mapping);
        auditService.record(currentUser.organizationId(), mapping.getBranch().getId(),
                AuditEntityType.HKS_WORKPLACE_MAPPING, id, AuditAction.ACTIVATE,
                Map.of("fromActive", false, "toActive", true,
                        "externalWorkplaceType", mapping.getExternalWorkplaceType(),
                        "mappingStatus", mapping.getVerificationStatus()));
        return toResponse(mapping);
    }

    @Transactional
    public HksWorkplaceMappingResponse deactivate(UUID id) {
        HksWorkplaceMapping mapping = getForUpdate(id);
        if (!mapping.isActive()) return toResponse(mapping);
        mapping.deactivate();
        mapping = repository.saveAndFlush(mapping);
        auditService.record(currentUser.organizationId(), mapping.getBranch().getId(),
                AuditEntityType.HKS_WORKPLACE_MAPPING, id, AuditAction.DEACTIVATE,
                Map.of("fromActive", true, "toActive", false,
                        "externalWorkplaceType", mapping.getExternalWorkplaceType(),
                        "mappingStatus", mapping.getVerificationStatus()));
        return toResponse(mapping);
    }

    @Transactional(readOnly = true)
    public VerificationTarget verificationTarget(UUID id) {
        HksWorkplaceMapping mapping = get(id);
        return new VerificationTarget(mapping.getId(), mapping.getAccount().getId(),
                mapping.getExternalWorkplaceType(), mapping.getExternalId(), mapping.getDisplayNameSnapshot());
    }

    @Transactional
    public HksWorkplaceMappingResponse recordRemoteVerification(UUID id, boolean observed, String remoteDisplayName) {
        HksWorkplaceMapping mapping = getForUpdate(id);
        mapping.recordRemoteVerification(observed, remoteDisplayName, Instant.now());
        mapping = repository.saveAndFlush(mapping);
        auditService.record(currentUser.organizationId(), mapping.getBranch().getId(),
                AuditEntityType.HKS_WORKPLACE_MAPPING, id, AuditAction.VERIFY,
                Map.of("externalWorkplaceType", mapping.getExternalWorkplaceType(),
                        "remoteVerificationStatus", mapping.getRemoteVerificationStatus()));
        return toResponse(mapping);
    }

    public record VerificationTarget(UUID mappingId, UUID accountId, String externalWorkplaceType,
                                     String externalId, String displayNameSnapshot) {}

    private HksWorkplaceMapping get(UUID id) {
        return repository.findByIdAndOrganizationId(id, currentUser.organizationId())
                .orElseThrow(HksResourceNotFoundException::new);
    }
    private HksWorkplaceMapping getForUpdate(UUID id) {
        return repository.findByIdForUpdate(id, currentUser.organizationId())
                .orElseThrow(HksResourceNotFoundException::new);
    }
    private static HksWorkplaceMappingResponse toResponse(HksWorkplaceMapping mapping) {
        return new HksWorkplaceMappingResponse(mapping.getId(), mapping.getOrganization().getId(),
                mapping.getAccount().getId(), mapping.getBranch().getId(), mapping.getExternalWorkplaceType(),
                mapping.getExternalId(), mapping.getDisplayNameSnapshot(), mapping.getVerificationStatus(),
                mapping.isActive(), mapping.getVerifiedAt(),
                mapping.getVerifiedBy() == null ? null : mapping.getVerifiedBy().getId(),
                mapping.getCreatedAt(), mapping.getUpdatedAt(), mapping.getRemoteVerificationStatus(),
                mapping.getRemoteDisplayNameSnapshot(), mapping.getRemotelyObservedAt(),
                mapping.getLastRemoteVerifiedAt());
    }
}
