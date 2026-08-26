package com.halerp.backend.producer.persistence;

import com.halerp.backend.producer.domain.Producer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ProducerRepository extends JpaRepository<Producer, UUID> {
    List<Producer> findAllByOrganizationIdOrderByNameAsc(UUID organizationId);
}
