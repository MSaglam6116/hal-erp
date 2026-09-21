package com.halerp.backend.hks.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.hks.api.dto.*;
import com.halerp.backend.hks.domain.*;
import com.halerp.backend.hks.persistence.*;
import com.halerp.backend.product.domain.*;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.EntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
public class HksProductMappingService {
    private final HksProductMappingRepository repository;
    private final HksAccountRepository accountRepository;
    private final HksReferenceEntryRepository referenceRepository;
    private final CurrentUser currentUser;
    private final EntityManager entityManager;
    private final AuditService auditService;
    public HksProductMappingService(HksProductMappingRepository repository, HksAccountRepository accountRepository,
            HksReferenceEntryRepository referenceRepository, CurrentUser currentUser,
            EntityManager entityManager, AuditService auditService) {
        this.repository = repository; this.accountRepository = accountRepository; this.referenceRepository = referenceRepository; this.currentUser = currentUser;
        this.entityManager = entityManager; this.auditService = auditService;
    }

    @Transactional
    public HksProductMappingResponse create(UUID accountId, CreateHksProductMappingRequest request) {
        UUID organizationId = currentUser.organizationId();
        HksAccount account = accountRepository.findByIdAndOrganizationId(accountId, organizationId)
                .orElseThrow(HksResourceNotFoundException::new);
        requireObservedIdentity(organizationId, accountId, "URUNLER", request.hksProductId(), "");
        if (request.hksVarietyId() != null && !request.hksVarietyId().isBlank()) {
            requireObservedIdentity(organizationId, accountId, "URUN_CINSLERI", request.hksVarietyId(), request.hksProductId());
        }
        if (request.hksQuantityUnitId() != null && !request.hksQuantityUnitId().isBlank()) {
            requireObservedIdentity(organizationId, accountId, "URUN_MIKTAR_BIRIMLERI",
                    request.hksProductId() + ":" + request.hksQuantityUnitId(), "");
        }
        OfficialProduct product = entityManager.find(OfficialProduct.class, request.officialProductId());
        if (product == null) throw new HksResourceNotFoundException();
        OfficialProductVariant variant = request.officialVariantId() == null ? null
                : entityManager.find(OfficialProductVariant.class, request.officialVariantId());
        if (request.officialVariantId() != null && variant == null) throw new HksResourceNotFoundException();
        HksProductMapping mapping = new HksProductMapping(account.getOrganization(), account,
                request.hksProductId(), request.hksVarietyId(), request.hksQuantityUnitId(), product, variant);
        try { mapping = repository.saveAndFlush(mapping); }
        catch (DataIntegrityViolationException exception) {
            throw new HksConfigurationConflictException("This HKS product identity is already mapped");
        }
        auditService.record(organizationId, null, AuditEntityType.HKS_PRODUCT_MAPPING, mapping.getId(),
                AuditAction.CREATE, Map.of("hksProductId", mapping.getHksProductId(),
                        "mappingStatus", mapping.getStatus()));
        return response(mapping);
    }

    @Transactional(readOnly = true)
    public List<HksProductMappingResponse> findAll(UUID accountId) {
        UUID organizationId = currentUser.organizationId();
        if (!accountRepository.existsByIdAndOrganizationId(accountId, organizationId)) throw new HksResourceNotFoundException();
        return repository.findAllByOrganizationIdAndAccountIdOrderByCreatedAtDesc(organizationId, accountId)
                .stream().map(HksProductMappingService::response).toList();
    }

    @Transactional
    public HksProductMappingResponse approve(UUID id) {
        HksProductMapping mapping = repository.findForUpdate(id, currentUser.organizationId())
                .orElseThrow(HksResourceNotFoundException::new);
        mapping.approve(entityManager.getReference(AppUser.class, currentUser.userId()), Instant.now());
        repository.saveAndFlush(mapping);
        auditService.record(currentUser.organizationId(), null, AuditEntityType.HKS_PRODUCT_MAPPING, id,
                AuditAction.CONFIRM, Map.of("hksProductId", mapping.getHksProductId(),
                        "mappingStatus", mapping.getStatus()));
        return response(mapping);
    }

    @Transactional
    public HksProductMappingResponse reject(UUID id) {
        HksProductMapping mapping = repository.findForUpdate(id, currentUser.organizationId())
                .orElseThrow(HksResourceNotFoundException::new);
        mapping.reject();
        repository.saveAndFlush(mapping);
        auditService.record(currentUser.organizationId(), null, AuditEntityType.HKS_PRODUCT_MAPPING, id,
                AuditAction.UPDATE, Map.of("hksProductId", mapping.getHksProductId(),
                        "mappingStatus", mapping.getStatus()));
        return response(mapping);
    }

    private static HksProductMappingResponse response(HksProductMapping mapping) {
        return new HksProductMappingResponse(mapping.getId(), mapping.getOrganization().getId(),
                mapping.getAccount().getId(), mapping.getHksProductId(), emptyToNull(mapping.getHksVarietyId()),
                emptyToNull(mapping.getHksQuantityUnitId()), mapping.getOfficialProduct().getId(),
                mapping.getOfficialVariant() == null ? null : mapping.getOfficialVariant().getId(),
                mapping.getStatus(), mapping.getApprovedAt(),
                mapping.getApprovedBy() == null ? null : mapping.getApprovedBy().getId(),
                mapping.getCreatedAt(), mapping.getUpdatedAt());
    }
    private void requireObservedIdentity(UUID organizationId, UUID accountId, String dataset,
                                         String externalId, String parentExternalId) {
        if (!referenceRepository.existsByOrganizationIdAndAccountIdAndDatasetAndExternalIdAndParentExternalId(
                organizationId, accountId, dataset, externalId, parentExternalId)) {
            throw new HksConfigurationConflictException("The selected HKS reference identity has not been observed for this account");
        }
    }
    private static String emptyToNull(String value) { return value == null || value.isEmpty() ? null : value; }
}
