package com.halerp.backend.hks.persistence;

import com.halerp.backend.hks.domain.HksRusumNotificationTypeClassification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HksRusumNotificationTypeClassificationRepository extends JpaRepository<HksRusumNotificationTypeClassification, UUID> {
    Optional<HksRusumNotificationTypeClassification> findByOrganizationIdAndAccountIdAndReferenceExternalId(
            UUID organizationId, UUID accountId, String referenceExternalId);
    List<HksRusumNotificationTypeClassification> findAllByOrganizationIdAndAccountIdOrderByReferenceExternalIdAsc(
            UUID organizationId, UUID accountId);
}
