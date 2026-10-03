package com.halerp.backend.producer.application;

import com.halerp.backend.shared.validation.InputRules;

import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.organization.application.OrganizationNotFoundException;
import com.halerp.backend.producer.api.dto.CreateProducerRequest;
import com.halerp.backend.producer.api.dto.ProducerResponse;
import com.halerp.backend.producer.domain.Producer;
import com.halerp.backend.producer.persistence.ProducerRepository;
import com.halerp.backend.producer.api.dto.UpdateProducerRequest;
import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.shared.security.CurrentUser;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import org.springframework.data.domain.PageRequest;

@Service
public class ProducerService {
    private final ProducerRepository producerRepository;
    private final OrganizationRepository organizationRepository;
    private final CurrentUser currentUser;
    private final AuditService auditService;

    public ProducerService(ProducerRepository producerRepository, OrganizationRepository organizationRepository,
                           CurrentUser currentUser, AuditService auditService) {
        this.producerRepository = producerRepository;
        this.organizationRepository = organizationRepository;
        this.currentUser = currentUser; this.auditService = auditService;
    }

    @Transactional
    public ProducerResponse create(UUID organizationId, CreateProducerRequest request) {
        requireCurrentOrganization(organizationId);
        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new OrganizationNotFoundException(organizationId));
        Producer producer = new Producer(organization, request.producerType(), request.name().trim(),
                trimToNull(request.nationalId()), trimToNull(request.taxNumber()),
                trimToNull(request.taxOffice()), InputRules.normalizePhone(request.phone()), InputRules.normalizeEmail(request.email()),
                trimToNull(request.city()), trimToNull(request.district()), trimToNull(request.address()));
        producer = producerRepository.saveAndFlush(producer);
        auditService.record(organizationId, null, AuditEntityType.PRODUCER, producer.getId(),
                AuditAction.CREATE, Map.of("businessNumber", producer.getBusinessNumber(), "entityLabel", producer.getName()));
        return toResponse(producer);
    }

    @Transactional(readOnly = true)
    public List<ProducerResponse> findByOrganization(UUID organizationId) {
        requireOrganization(organizationId);
        return producerRepository.findAllByOrganizationIdOrderByNameAsc(organizationId).stream()
                .map(ProducerService::toResponse).toList();
    }
    @Transactional(readOnly = true)
    public List<ProducerResponse> searchForSelection(UUID organizationId, String query, Boolean active, int limit) {
        requireCurrentOrganization(organizationId);
        if (!organizationRepository.existsById(organizationId)) throw new OrganizationNotFoundException(organizationId);
        String term = boundedQuery(query);
        return producerRepository.searchForSelection(organizationId, term, active,
                PageRequest.of(0, Math.min(50, Math.max(1, limit)))).stream().map(ProducerService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ProducerResponse findById(UUID id) { return toResponse(getProducer(id)); }

    @Transactional
    public ProducerResponse updateActive(UUID id, boolean active) {
        Producer producer = producerRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ProducerNotFoundException(id));
        requireCurrentOrganization(producer.getOrganization().getId());
        if (producer.isActive() == active) return toResponse(producer);
        boolean before = producer.isActive();
        producer.setActive(active);
        producerRepository.saveAndFlush(producer);
        auditService.record(producer.getOrganization().getId(), null, AuditEntityType.PRODUCER, id,
                active ? AuditAction.ACTIVATE : AuditAction.DEACTIVATE,
                Map.of("fromActive", before, "toActive", active));
        return toResponse(producer);
    }
    @Transactional
    public ProducerResponse update(UUID id, UpdateProducerRequest request) {
        Producer producer = producerRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ProducerNotFoundException(id));
        requireCurrentOrganization(producer.getOrganization().getId());
        String name=request.name().trim(), taxOffice=trimToNull(request.taxOffice()), phone=InputRules.normalizePhone(request.phone()),
                email=normalizeEmail(request.email()), city=trimToNull(request.city()), district=trimToNull(request.district()),
                address=trimToNull(request.address());
        List<String> changed=new ArrayList<>();
        changed(changed,"name",producer.getName(),name); changed(changed,"taxOffice",producer.getTaxOffice(),taxOffice);
        changed(changed,"phone",producer.getPhone(),phone); changed(changed,"email",producer.getEmail(),email);
        changed(changed,"city",producer.getCity(),city); changed(changed,"district",producer.getDistrict(),district);
        changed(changed,"address",producer.getAddress(),address);
        if(changed.isEmpty()) return toResponse(producer);
        producer.updateDetails(name,taxOffice,phone,email,city,district,address); producerRepository.saveAndFlush(producer);
        auditService.record(producer.getOrganization().getId(),null,AuditEntityType.PRODUCER,producer.getId(),AuditAction.UPDATE,Map.of("changedFields",changed));
        return toResponse(producer);
    }

    private Producer getProducer(UUID id) {
        return producerRepository.findById(id).orElseThrow(() -> new ProducerNotFoundException(id));
    }

    private void requireOrganization(UUID id) {
        if (!organizationRepository.existsById(id)) throw new OrganizationNotFoundException(id);
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
    private static String boundedQuery(String value) { String term = value == null ? "" : value.trim(); return term.substring(0, Math.min(100, term.length())); }
    private static String normalizeEmail(String value){String email=trimToNull(value);return email==null?null:email.toLowerCase(Locale.ROOT);}
    private void requireCurrentOrganization(UUID organizationId){if(!currentUser.organizationId().equals(organizationId))throw new AccessDeniedException("Access denied");}
    private static void changed(List<String> fields,String field,Object before,Object after){if(!Objects.equals(before,after))fields.add(field);}

    private static ProducerResponse toResponse(Producer producer) {
        return new ProducerResponse(producer.getId(), producer.getBusinessNumber(), producer.getOrganization().getId(),
                producer.getProducerType(), producer.getName(), producer.getNationalId(), producer.getTaxNumber(),
                producer.getTaxOffice(), producer.getPhone(), producer.getEmail(), producer.getCity(),
                producer.getDistrict(), producer.getAddress(), producer.isActive(),
                producer.getCreatedAt(), producer.getUpdatedAt());
    }
}
