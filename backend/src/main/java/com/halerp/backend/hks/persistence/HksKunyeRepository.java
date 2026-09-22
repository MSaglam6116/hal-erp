package com.halerp.backend.hks.persistence;

import com.halerp.backend.hks.domain.HksKunye;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HksKunyeRepository extends JpaRepository<HksKunye, UUID> {
    Optional<HksKunye> findByIdAndOrganizationId(UUID id, UUID organizationId);
    Optional<HksKunye> findByOrganizationIdAndAccountIdAndExternalKunyeNo(
            UUID organizationId, UUID accountId, String externalKunyeNo);
    List<HksKunye> findAllByOrganizationIdAndAccountIdOrderByLastObservedAtDesc(UUID organizationId, UUID accountId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select kunye from HksKunye kunye where kunye.id=:id and kunye.organization.id=:organizationId")
    Optional<HksKunye> findForUpdate(@Param("id") UUID id, @Param("organizationId") UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select kunye from HksKunye kunye where kunye.organization.id=:organizationId "
            + "and kunye.account.id=:accountId and kunye.externalKunyeNo=:externalKunyeNo")
    Optional<HksKunye> findForUpdateByExternalKunyeNo(@Param("organizationId") UUID organizationId,
            @Param("accountId") UUID accountId, @Param("externalKunyeNo") String externalKunyeNo);
}
