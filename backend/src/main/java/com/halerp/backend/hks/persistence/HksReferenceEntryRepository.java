package com.halerp.backend.hks.persistence;

import com.halerp.backend.hks.domain.HksReferenceEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HksReferenceEntryRepository extends JpaRepository<HksReferenceEntry, UUID> {
    boolean existsByOrganizationIdAndAccountIdAndDatasetAndExternalIdAndParentExternalId(
            UUID organizationId, UUID accountId, String dataset, String externalId, String parentExternalId);
    boolean existsByOrganizationIdAndAccountIdAndDatasetAndExternalIdAndParentExternalIdAndCurrentlyObservedTrue(
            UUID organizationId, UUID accountId, String dataset, String externalId, String parentExternalId);
    Optional<HksReferenceEntry> findByOrganizationIdAndAccountIdAndDatasetAndExternalIdAndParentExternalId(
            UUID organizationId, UUID accountId, String dataset, String externalId, String parentExternalId);
    List<HksReferenceEntry> findAllByOrganizationIdAndAccountIdAndDatasetAndParentExternalIdOrderByDisplayNameAscExternalIdAsc(
            UUID organizationId, UUID accountId, String dataset, String parentExternalId);
}
