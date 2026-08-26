package com.halerp.backend.commercial.persistence;

import com.halerp.backend.commercial.domain.CommercialChargeDefinition;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.*;

public interface CommercialChargeDefinitionRepository extends JpaRepository<CommercialChargeDefinition, UUID> {
    boolean existsByOrganizationIdAndCode(UUID organizationId, String code);
    List<CommercialChargeDefinition> findAllByOrganizationIdOrderByNameAsc(UUID organizationId);
}
