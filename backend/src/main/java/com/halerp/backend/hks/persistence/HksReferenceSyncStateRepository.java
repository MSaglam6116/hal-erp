package com.halerp.backend.hks.persistence;

import com.halerp.backend.hks.domain.HksReferenceSyncState;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface HksReferenceSyncStateRepository extends JpaRepository<HksReferenceSyncState, UUID> {
    Optional<HksReferenceSyncState> findByOrganizationIdAndAccountIdAndDatasetAndCriteriaKey(
            UUID organizationId, UUID accountId, String dataset, String criteriaKey);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select state from HksReferenceSyncState state where state.organization.id=:organizationId " +
            "and state.account.id=:accountId and state.dataset=:dataset and state.criteriaKey=:criteriaKey")
    Optional<HksReferenceSyncState> findForUpdate(@Param("organizationId") UUID organizationId,
            @Param("accountId") UUID accountId, @Param("dataset") String dataset,
            @Param("criteriaKey") String criteriaKey);
}
