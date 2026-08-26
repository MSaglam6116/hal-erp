package com.halerp.backend.producer.application;

import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.organization.application.OrganizationNotFoundException;
import com.halerp.backend.producer.api.dto.CreateProducerRequest;
import com.halerp.backend.producer.api.dto.ProducerResponse;
import com.halerp.backend.producer.domain.Producer;
import com.halerp.backend.producer.persistence.ProducerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class ProducerService {
    private final ProducerRepository producerRepository;
    private final OrganizationRepository organizationRepository;

    public ProducerService(ProducerRepository producerRepository, OrganizationRepository organizationRepository) {
        this.producerRepository = producerRepository;
        this.organizationRepository = organizationRepository;
    }

    @Transactional
    public ProducerResponse create(UUID organizationId, CreateProducerRequest request) {
        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new OrganizationNotFoundException(organizationId));
        Producer producer = new Producer(organization, request.producerType(), request.name().trim(),
                trimToNull(request.nationalId()), trimToNull(request.taxNumber()),
                trimToNull(request.taxOffice()), trimToNull(request.phone()), trimToNull(request.email()),
                trimToNull(request.city()), trimToNull(request.district()), trimToNull(request.address()));
        return toResponse(producerRepository.save(producer));
    }

    @Transactional(readOnly = true)
    public List<ProducerResponse> findByOrganization(UUID organizationId) {
        requireOrganization(organizationId);
        return producerRepository.findAllByOrganizationIdOrderByNameAsc(organizationId).stream()
                .map(ProducerService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ProducerResponse findById(UUID id) { return toResponse(getProducer(id)); }

    @Transactional
    public ProducerResponse updateActive(UUID id, boolean active) {
        Producer producer = getProducer(id);
        producer.setActive(active);
        return toResponse(producerRepository.saveAndFlush(producer));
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

    private static ProducerResponse toResponse(Producer producer) {
        return new ProducerResponse(producer.getId(), producer.getOrganization().getId(),
                producer.getProducerType(), producer.getName(), producer.getNationalId(), producer.getTaxNumber(),
                producer.getTaxOffice(), producer.getPhone(), producer.getEmail(), producer.getCity(),
                producer.getDistrict(), producer.getAddress(), producer.isActive(),
                producer.getCreatedAt(), producer.getUpdatedAt());
    }
}
